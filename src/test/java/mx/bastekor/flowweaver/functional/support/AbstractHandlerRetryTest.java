package mx.bastekor.flowweaver.functional.support;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import mx.bastekor.flowweaver.config.properties.FlowWeaverBehaviorProperties;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.enums.OutputMode;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import mx.bastekor.flowweaver.handler.LoggingFlowWeaverResultHandler;
import mx.bastekor.flowweaver.service.FlowWeaverAspectService;
import mx.bastekor.flowweaver.util.FlowWeaverTemplateResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.PROCESS_STATUS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/**
 * Contrato común de entrega, reintentos y autocorrección de separadores.
 * Cada escenario concreto solo indica cómo disparar su flujo healthy.
 */
public abstract class AbstractHandlerRetryTest {

    @MockBean
    protected FlowWeaverResultHandler handler;

    @Autowired
    protected FlowWeaverFrameProperties frameProperties;

    @Autowired
    protected FlowWeaverBehaviorProperties behaviorProperties;

    @Autowired
    protected FlowWeaverTemplateResolver templateResolver;

    protected final List<FlowWeaverResponse> captured = new CopyOnWriteArrayList<>();
    protected final AtomicInteger attempts = new AtomicInteger();

    protected Logger logger;
    protected SafeListAppender appender;
    protected CountDownLatch latch;
    protected LoggingFlowWeaverResultHandler delegate;

    /** Dispara un flujo anotado que termina correctamente. */
    protected abstract Object executeHealthyFlow();

    @BeforeEach
    void baseSetUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        captured.clear();
        attempts.set(0);
        Mockito.reset(handler);

        frameProperties.setOutputMode(OutputMode.SINGLE_LINE);
        frameProperties.setEntrySeparator(";");
        frameProperties.setPairSeparator(":");
        behaviorProperties.setPrintFallback(true);

        delegate = new LoggingFlowWeaverResultHandler(frameProperties, templateResolver);
        latch = new CountDownLatch(1);

        logger = (Logger) LoggerFactory.getLogger(FlowWeaverAspectService.class);
        appender = new SafeListAppender();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void baseTearDown() {
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void recoverableExternalFailureIsRetried() {
        latch = new CountDownLatch(2);
        doAnswer(invocation -> {
            int attempt = attempts.incrementAndGet();
            FlowWeaverResponse rs = invocation.getArgument(0);
            captured.add(rs);
            latch.countDown();
            if (attempt == 1) {
                throw new FlowWeaverException("fallo temporal", StatusEnum.EXTERNAL_FAILURE, true);
            }
            delegate.handle(rs);
            return null;
        }).when(handler).handle(any(FlowWeaverResponse.class));

        assertNotNull(executeHealthyFlow());
        await();

        assertEquals(2, attempts.get());
        assertEquals(2, captured.size());
        assertEquals(captured.get(0).getRequestDTO().getId(), captured.get(1).getRequestDTO().getId());
        assertFalse(loggedMessages().stream().anyMatch(message -> message.contains("Se agotaron")));
    }

    @Test
    void nonRecoverableExternalFailureStopsAndPrintsFallback() {
        doAnswer(invocation -> {
            attempts.incrementAndGet();
            FlowWeaverResponse rs = invocation.getArgument(0);
            captured.add(rs);
            latch.countDown();
            throw new FlowWeaverException("fallo definitivo", StatusEnum.EXTERNAL_FAILURE, false);
        }).when(handler).handle(any(FlowWeaverResponse.class));

        assertNotNull(executeHealthyFlow());
        await();
        awaitFallbackLog();

        assertEquals(1, attempts.get());
        assertEquals(StatusEnum.EXTERNAL_FAILURE, captured.get(0).getFields().get(PROCESS_STATUS));
        assertTrue(loggedMessages().stream().anyMatch(message -> message.contains(" - Flow Weaver Result(")));
    }

    @Test
    void genericExceptionIsReportedAsExternalError() {
        doAnswer(invocation -> {
            attempts.incrementAndGet();
            FlowWeaverResponse rs = invocation.getArgument(0);
            captured.add(rs);
            latch.countDown();
            throw new IllegalStateException("boom");
        }).when(handler).handle(any(FlowWeaverResponse.class));

        assertNotNull(executeHealthyFlow());
        await();
        awaitFallbackLog();

        assertEquals(1, attempts.get());
        assertEquals(StatusEnum.EXTERNAL_ERROR, captured.get(0).getFields().get(PROCESS_STATUS));
    }

    @Test
    void printFallbackDisabledSuppressesTheDefaultTrace() {
        behaviorProperties.setPrintFallback(false);
        doAnswer(invocation -> {
            attempts.incrementAndGet();
            latch.countDown();
            throw new FlowWeaverException("fallo definitivo", StatusEnum.EXTERNAL_FAILURE, false);
        }).when(handler).handle(any(FlowWeaverResponse.class));

        assertNotNull(executeHealthyFlow());
        await();
        waitBriefly();

        assertEquals(1, attempts.get());
        assertFalse(loggedMessages().stream().anyMatch(message -> message.contains(" - Flow Weaver Result(")));
    }

    @Test
    void separatorCollisionIsAutocorrectedAndRetried() {
        frameProperties.setOutputMode(OutputMode.SINGLE_LINE);
        frameProperties.setEntrySeparator("|");
        frameProperties.setPairSeparator("|");
        latch = new CountDownLatch(2);
        doAnswer(invocation -> {
            attempts.incrementAndGet();
            FlowWeaverResponse rs = invocation.getArgument(0);
            latch.countDown();
            delegate.handle(rs);
            return null;
        }).when(handler).handle(any(FlowWeaverResponse.class));

        assertNotNull(executeHealthyFlow());
        await();

        assertEquals(2, attempts.get());
        assertEquals(OutputMode.DUAL_LINE, frameProperties.getOutputMode());
        assertEquals("|", frameProperties.getEntrySeparator());
        assertEquals("=", frameProperties.getPairSeparator());
    }

    protected void await() {
        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS), "No se completaron los intentos esperados");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrumpido mientras se esperaban los intentos", e);
        }
    }

    protected void awaitFallbackLog() {
        for (int i = 0; i < 50; i++) {
            if (loggedMessages().stream().anyMatch(message -> message.contains(" - Flow Weaver Result("))) {
                return;
            }
            waitBriefly();
        }
        assertTrue(loggedMessages().stream().anyMatch(message -> message.contains(" - Flow Weaver Result(")),
                "No se emitió la traza por default");
    }

    protected void waitBriefly() {
        try {
            Thread.sleep(20);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    protected List<String> loggedMessages() {
        return appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }
}
