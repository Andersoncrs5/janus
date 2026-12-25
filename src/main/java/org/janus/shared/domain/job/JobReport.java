package org.janus.shared.domain.job;

/**
 * What became of a job.
 *
 * @param text for operators
 */
public record JobReport(boolean isGood, String text) {

    public static JobReport done(String text) {
        return new JobReport(true, text);
    }

    public static JobReport failed(String text) {
        return new JobReport(false, text);
    }
}
