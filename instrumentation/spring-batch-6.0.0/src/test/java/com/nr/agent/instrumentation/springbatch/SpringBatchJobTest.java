/*
 *
 *  * Copyright 2026 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */
package com.nr.agent.instrumentation.springbatch;

import com.newrelic.agent.introspec.InstrumentationTestConfig;
import com.newrelic.agent.introspec.InstrumentationTestRunner;
import com.newrelic.agent.introspec.Introspector;
import com.newrelic.agent.introspec.TracedMetricData;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.support.TaskExecutorJobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.support.ResourcelessJobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.core.task.SyncTaskExecutor;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(InstrumentationTestRunner.class)
@InstrumentationTestConfig(includePrefixes = { "org.springframework.batch" })
public class SpringBatchJobTest {

    @Test
    public void taskletJob_isNamedAfterJobAndTracesStep() throws Exception {
        JobRepository repository = new ResourcelessJobRepository();
        Step step = new StepBuilder("taskletStep", repository)
                .tasklet((contribution, chunkContext) -> RepeatStatus.FINISHED)
                .build();
        Job job = new JobBuilder("taskletJob", repository).start(step).build();

        JobExecution execution = launch(job, repository);

        assertEquals(ExitStatus.COMPLETED.getExitCode(), execution.getExitStatus().getExitCode());
        Introspector introspector = InstrumentationTestRunner.getIntrospector();
        assertJobTransactionRecorded(introspector);

        String transactionName = "OtherTransaction/SpringBatch/Job/taskletJob";
        assertTrue(introspector.getTransactionNames().contains(transactionName));

        Map<String, TracedMetricData> metrics = introspector.getMetricsForTransaction(transactionName);
        assertNotNull(metrics.get("SpringBatch/Step/execute/taskletStep"));
        assertEquals(1, metrics.get("SpringBatch/Step/execute/taskletStep").getCallCount());
    }

    @Test
    public void chunkJob_tracesItemWriterAndReportsCounts() throws Exception {
        JobRepository repository = new ResourcelessJobRepository();
        List<String> items = Arrays.asList("a", "b", "c");
        ItemWriter<String> writer = chunk -> { };
        Step step = new StepBuilder("chunkStep", repository)
                .<String, String>chunk(10)
                .reader(new ListItemReader<>(items))
                .writer(writer)
                .build();
        Job job = new JobBuilder("chunkJob", repository).start(step).build();

        JobExecution execution = launch(job, repository);

        assertEquals(ExitStatus.COMPLETED.getExitCode(), execution.getExitStatus().getExitCode());
        Introspector introspector = InstrumentationTestRunner.getIntrospector();
        assertJobTransactionRecorded(introspector);

        String transactionName = "OtherTransaction/SpringBatch/Job/chunkJob";
        Map<String, TracedMetricData> metrics = introspector.getMetricsForTransaction(transactionName);
        assertNotNull(metrics.get("SpringBatch/Step/execute/chunkStep"));

        Map<String, Integer> counters = introspector.getUnscopedMetrics().entrySet().stream()
                .filter(e -> e.getKey().startsWith("SpringBatch/Job/chunkJob"))
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, e -> e.getValue().getCallCount()));
        assertEquals(Integer.valueOf(1), counters.get("SpringBatch/Job/chunkJob/COMPLETED"));
        assertEquals(Integer.valueOf(3), counters.get("SpringBatch/Job/chunkJob/Step/chunkStep/read"));
        assertEquals(Integer.valueOf(3), counters.get("SpringBatch/Job/chunkJob/Step/chunkStep/write"));
    }

    private void assertJobTransactionRecorded(Introspector introspector) {
        assertEquals("No transaction was recorded, so the Spring Batch weave classes were not applied. "
                + "This module requires Java 17; run the tests with -Ptest17 (add it to the IntelliJ Gradle run configuration args).",
                1, introspector.getFinishedTransactionCount(1000));
    }

    private JobExecution launch(Job job, JobRepository repository) throws Exception {
        TaskExecutorJobOperator operator = new TaskExecutorJobOperator();
        operator.setJobRepository(repository);
        operator.setJobRegistry(new MapJobRegistry());
        operator.setTaskExecutor(new SyncTaskExecutor());
        operator.afterPropertiesSet();
        JobParameters parameters = new JobParametersBuilder().addString("run", job.getName()).toJobParameters();
        return operator.start(job, parameters);
    }
}
