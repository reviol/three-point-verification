package example.tpv.protocol;

/** Classes of an asynchronous outcome as the waiting protocol tells them apart. */
public enum Outcome {
    COMPLETED_ON_TIME,
    COMPLETED_LATE,
    NOT_PROCESSED,
    PROCESSED_INCORRECTLY
}
