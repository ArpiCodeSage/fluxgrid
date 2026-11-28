package com.fluxgrid.fluxgrid.service;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component 
public class BackoffPolicy {
    private final long baseMillis;
    private final long maxMillis;
    public BackoffPolicy(@Value("${fluxgrid.retry.base-ms:2000}") long baseMillis, @Value("${fluxgrid.retry.max-ms:60000}") long maxMillis)
    {
        this.baseMillis=baseMillis;
        this.maxMillis=maxMillis;
    }
    //we wait before the next try. attempts=how many times the job has already run.
    public Duration delayFor(int attempts)
    {
        long full=fullDelayMillis(attempts);
        long half=full/2;
        long jitter=ThreadLocalRandom.current().nextLong(half+1);
        return Duration.ofMillis(half+jitter);
    }

    public long fullDelayMillis(int attempts)
    {
        int exponent=Math.max(0,Math.min(attempts-1,30));
        long delay=baseMillis*(1L<<exponent);

        return Math.min(delay,maxMillis);

    }
    
}
