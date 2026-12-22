package com.siel.campaignapi.scheduler;

import org.quartz.spi.JobFactory;
import org.quartz.Job;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.SchedulerFactory;
import org.quartz.impl.StdSchedulerFactory;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class QuartzConfig {
    @Bean
    public JobFactory jobFactory(AutowireCapableBeanFactory beanFactory) {
        return (bundle, scheduler) -> {
            Object job = beanFactory.createBean(bundle.getJobDetail().getJobClass());
            return (Job) job;
        };
    }	

    @Bean
    public Scheduler scheduler(JobFactory jobFactory) throws SchedulerException {
        SchedulerFactory schedulerFactory = new StdSchedulerFactory();
        Scheduler scheduler = schedulerFactory.getScheduler();
        scheduler.setJobFactory(jobFactory);
        scheduler.start();
        return scheduler;
    }
}
