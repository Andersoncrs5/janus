package org.janus.shared.domain.job;

/**
 * What became of a job.
 *
 * @param mayRecover whether it could work a bit later, so that Janus tries again
 * @param text       for operators
 */
public record JobReport(boolean isGood, boolean mayRecover, String text) {

    public static JobReport done(String text) {
        return new JobReport(true, false, text);
    }

    public static JobReport failed(String text) {
        return new JobReport(false, true, text);
    }

    /**
     * It failed, and will again until somebody does something about it.
     */
    public static JobReport needsSomebody(String text) {
        return new JobReport(false, false, text);
    }
}
