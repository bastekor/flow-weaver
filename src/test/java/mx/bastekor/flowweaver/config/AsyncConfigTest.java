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
        ThreadContainer parent = FlowWeaverContext.getCurrentThreadContainer();
        Runnable decorated = new AsyncConfig.FlowWeaverTaskDecorator().decorate(() ->
                assertSame(parent, FlowWeaverContext.getCurrentThreadContainer()));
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

        assertNull(error.get());
    }

    @Test
    void taskDecorator_doesNotOverwriteOrClearExistingChildContext() throws Exception {
        FlowWeaverContext.clearCurrentThreadContainer();
        Runnable decorated = new AsyncConfig.FlowWeaverTaskDecorator().decorate(() ->
                assertTrue(FlowWeaverContext.peekThreadContainerExists()));
        AtomicReference<Throwable> error = new AtomicReference<>();

        Thread child = new Thread(() -> {
            try {
                ThreadContainer own = new ThreadContainer();
                FlowWeaverContext.setCurrentThreadContainer(own);
                decorated.run();
                assertSame(own, FlowWeaverContext.getCurrentThreadContainer());
            } catch (Throwable t) {
                error.set(t);
            }
        });
        child.start();
        child.join();

        assertNull(error.get());
    }
}
