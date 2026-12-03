package mx.bastekor.flowweaver.config;

import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.context.ThreadContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AsyncConfigTest {

    @AfterEach
    void tearDown() {
        FlowWeaverContext.clearCurrentThreadContainer();
    }

    @Test
    void flowWeaverExecutor_isConfigured() {
        Executor executor = new AsyncConfig().flowWeaverExecutor();

        ThreadPoolTaskExecutor taskExecutor = (ThreadPoolTaskExecutor) executor;
        assertEquals(2, taskExecutor.getCorePoolSize());
        assertEquals(4, taskExecutor.getMaxPoolSize());
        assertEquals(100, taskExecutor.getQueueCapacity());
        assertEquals("flow-weaver-", taskExecutor.getThreadNamePrefix());
        assertNotNull(taskExecutor);
    }

    @Test
    void taskDecorator_propagatesParentContextAndClearsIt() throws Exception {
        FlowWeaverContext.clearCurrentThreadContainer();
        FlowWeaverContext.open("corr-parent");
        ThreadContainer parent = FlowWeaverContext.getCurrentThreadContainer();
        AtomicReference<String> childCorrelation = new AtomicReference<>();
        Runnable decorated = new AsyncConfig.FlowWeaverTaskDecorator().decorate(() ->
                childCorrelation.set(FlowWeaverContext.getCurrentThreadContainer().getCorrelationId()));
        AtomicReference<Throwable> error = new AtomicReference<>();

        Thread child = new Thread(() -> {
            try {
                FlowWeaverContext.clearCurrentThreadContainer();
                decorated.run();
                assertFalse(FlowWeaverContext.peekThreadContainerExists());
            } catch (Throwable t) {
                error.set(t);
            }
        });
        child.start();
        child.join();

        FlowWeaverContext.close();
        assertNull(error.get());
        assertEquals(parent.getCorrelationId(), childCorrelation.get());
    }

    @Test
    void taskDecorator_restoresExistingChildContext() throws Exception {
        FlowWeaverContext.clearCurrentThreadContainer();
        FlowWeaverContext.open("corr-parent");
        AtomicReference<String> seenCorrelation = new AtomicReference<>();
        Runnable decorated = new AsyncConfig.FlowWeaverTaskDecorator().decorate(() ->
                seenCorrelation.set(FlowWeaverContext.getCurrentThreadContainer().getCorrelationId()));
        AtomicReference<Throwable> error = new AtomicReference<>();

        Thread child = new Thread(() -> {
            try {
                ThreadContainer own = new ThreadContainer("corr-own", true);
                FlowWeaverContext.setCurrentThreadContainer(own);
                decorated.run();
                assertSame(own, FlowWeaverContext.getCurrentThreadContainer());
                assertEquals("corr-own", FlowWeaverContext.getCurrentThreadContainer().getCorrelationId());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                FlowWeaverContext.clearCurrentThreadContainer();
            }
        });
        child.start();
        child.join();

        FlowWeaverContext.close();
        assertNull(error.get());
        assertEquals("corr-parent", seenCorrelation.get());
    }

    @Test
    void taskDecorator_capturesSnapshotAtDecorationTime() throws Exception {
        FlowWeaverContext.clearCurrentThreadContainer();
        FlowWeaverContext.open("corr-1");
        AtomicReference<String> seen = new AtomicReference<>();
        Runnable decoratedCapture = new AsyncConfig.FlowWeaverTaskDecorator().decorate(() ->
                seen.set(FlowWeaverContext.getCurrentThreadContainer().getCorrelationId()));
        FlowWeaverContext.close();

        FlowWeaverContext.open("corr-2");
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread child = new Thread(() -> {
            try {
                FlowWeaverContext.clearCurrentThreadContainer();
                decoratedCapture.run();
                assertFalse(FlowWeaverContext.peekThreadContainerExists());
            } catch (Throwable t) {
                error.set(t);
            }
        });
        child.start();
        child.join();
        FlowWeaverContext.close();

        assertNull(error.get());
        assertEquals("corr-1", seen.get());
    }
}
