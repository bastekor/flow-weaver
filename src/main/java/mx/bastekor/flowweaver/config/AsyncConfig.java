package mx.bastekor.flowweaver.config;

import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Slf4j
@EnableAsync
@Configuration
public class AsyncConfig {

    @Bean(name = "flowWeaverExecutor")
    public Executor flowWeaverExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("flow-weaver-");
        executor.setTaskDecorator(new FlowWeaverTaskDecorator());
        executor.initialize();
        log.info("FlowWeaver Executor inicializado con TaskDecorator");

        return executor;
    }

    /**
     * TaskDecorator que propaga el contexto de FlowWeaver a threads async.
     * Captura snapshot al decorar y restaura el contexto previo del worker al finalizar.
     */
    public static class FlowWeaverTaskDecorator implements TaskDecorator {

        @Override
        public Runnable decorate(final Runnable runnable) {
            final FlowWeaverContext.Snapshot snapshot = FlowWeaverContext.snapshot();
            final String parentThreadName = Thread.currentThread().getName();

            return () -> {
                if (snapshot == null) {
                    runnable.run();
                    return;
                }
                log.debug("Contexto propagado de [{}] a [{}]", parentThreadName, Thread.currentThread().getName());
                FlowWeaverContext.runWith(snapshot, runnable);
            };
        }
    }
}