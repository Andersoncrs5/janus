# Scheduled Jobs

Janus does some things from time to time: it makes a new signing key when the current one is old, deletes what is of no
use anymore, and checks that nobody changed the audit log. The table `cron_jobs` says when, and `cron_job_runs` what
each run did. Operators see both at `/v1/job`, start a job without waiting for the night, pause it, or change when it
runs.

| Job                         | Runs at (UTC) | What it does                                                                                                  |
|-----------------------------|---------------|---------------------------------------------------------------------------------------------------------------|
| `rotate-signing-keys`       | 03:20         | Makes a new key for the tokens when the current one signs for longer than 90 days                             |
| `erase-deleted-users`       | 03:30         | Forgets who the users were that were deleted more than `ERASE_DELETED_USERS_AFTER` [ago](PERSONAL_DATA.md)    |
| `delete-old-rows`           | 03:40         | Deletes sessions, codes, letters and others that are [older than they may be](RETENTION.md)                   |
| `forget-audit-records`      | 04:00         | Deletes the records of the audit log that are [older than they may be](RETENTION.md)                          |
| `check-audit-log`           | 04:10         | Finds out whether somebody changed the [audit log](AUDIT.md)                                                  |
| `warn-of-expiring-api-keys` | 12:00         | Sends an e-mail to who has an [API key](API_KEYS.md) that stops working soon                                  |
| `send-snapshot`             | Never         | Tells other systems through Kafka [how everything is](EVENTS.md#start-to-listen-later). An operator starts it |

`JOBS_TIME_ZONE` changes the time zone, such as `America/Sao_Paulo`.

## How it works

- **One instance runs a job.** All of them look every five seconds for a job that is due, and the first one that takes
  its row runs it. They need nothing but the database for that.
- **A job is never missed.** When all instances were out at 03:40, the job runs as soon as one is back.
- **A job never runs twice at once**, also when an operator starts it while it runs. The answer is 409 then.
- **An instance may die.** It says every five seconds that it still runs its jobs. When nobody heard of it for two
  minutes, the run is `LOST` and the job may run again.
- **A job that fails tries again**: a minute later, then after two, four, eight and sixteen minutes (`JOB_RETRIES`),
  each a bit longer by chance. The history shows these runs with the trigger `RETRY`. Only when the last one fails does
  it wait for its next time, and the alert [`JanusJobFailed`](../../ops/docs/RUNBOOKS.md#janusjobfailed) tells somebody.
  The same happens when the instance dies. When an operator started the job it does not go again by itself: they see how
  it ends.
- **What a person has to look at does not go again.** When the audit log was changed, a second look finds the same.
- Every job may run again after it stopped in the middle.

## The API

| Request                          | Permission    | What it does                                                                                               |
|----------------------------------|---------------|------------------------------------------------------------------------------------------------------------|
| `GET /v1/job`                    | `jobs:read`   | The jobs, when each one runs next, and its last run                                                        |
| `GET /v1/job/{name}`             | `jobs:read`   | One of them                                                                                                |
| `GET /v1/job/{name}/run`         | `jobs:read`   | The history, the last runs first. `status=FAILED` finds the ones that failed                               |
| `GET /v1/job/run`                | `jobs:read`   | The history of all jobs. `job` finds one or some of them, and `startedAt_min` a time ([filters](LISTS.md)) |
| `GET /v1/job/{name}/run/{id}`    | `jobs:read`   | One run: what it did, or why it failed                                                                     |
| `POST /v1/job/{name}/run`        | `jobs:run`    | Starts the job now, and answers 202 with the run. Works with a paused job, too                             |
| `POST /v1/job/{name}/pause`      | `jobs:update` | The job does not run by itself anymore                                                                     |
| `POST /v1/job/{name}/resume`     | `jobs:update` | It does again, from the next time on                                                                       |
| `PUT /v1/job/{name}/schedule`    | `jobs:update` | `{"cron": "0 0 5 * * ?"}` changes when it runs, whatever the settings say                                  |
| `DELETE /v1/job/{name}/schedule` | `jobs:update` | The settings say again when it runs                                                                        |

A schedule has the fields second, minute, hour, day of the month, month, day of the week and, if you like, year. One of
the two days is `?`. The second is one number, because no job runs more often than once a minute:

| Schedule            | When                           |
|---------------------|--------------------------------|
| `0 20 3 * * ?`      | Every day at 03:20             |
| `0 0/15 * * * ?`    | Every quarter of an hour       |
| `0 0 6 ? * MON-FRI` | From Monday to Friday at 06:00 |
| `0 0 0 1 * ?`       | The first day of each month    |

## Know that all is well

- `janus_job_runs_seconds_count{name="…", outcome="failed"}` counts the runs that failed for good, `outcome="postponed"`
  the ones that go again soon, and `janus_job_runs_seconds_sum` says how long they take. See
  [OBSERVABILITY.md](../../ops/docs/OBSERVABILITY.md).
- `janus_queue_age_seconds{queue="jobs"}` is more than a minute only when no instance takes care of the jobs.
- Every run has a trace of its own, and `traceId` finds it. A run that an operator started belongs to the trace of the
  request.
- The [audit log](AUDIT.md) knows who started, paused or changed a job (`job.requested`, `job.updated`), and which ones
  failed (`job.failed`).
- The history goes back 90 days, or [as long as you say](RETENTION.md).

## Add a job

Make a bean that implements `Job` in the package `adapter.in.schedule` of the module, and write its schedule down in
`janus.cron-jobs.schedules`. Without a schedule it runs only when an operator starts it. Nothing else is needed: the
table, the API, the metrics and the traces come with it.

```java
@ApplicationScoped
@RequiredArgsConstructor
public class CleanJob implements Job {

    private final ICleanUseCase clean;

    @Override
    public String name() {
        return "clean";
    }

    @Override
    public String description() {
        return "Cleans";
    }

    @Override
    public JobReport run() {
        return JobReport.done(clean.execute() + " things cleaned");
    }
}
```

What runs all the time, such as sending the events and the e-mails, is no such job: it would fill the history. The
`janus.jobs` in the settings say how often that happens.
