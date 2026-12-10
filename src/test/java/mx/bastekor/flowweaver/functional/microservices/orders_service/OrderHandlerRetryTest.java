package mx.bastekor.flowweaver.functional.microservices.orders_service;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.config.properties.FlowWeaverBehaviorProperties;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.enums.OutputMode;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.functional.microservices.orders_service.service.OrderService;
import mx.bastekor.flowweaver.functional.support.SafeListAppender;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.PROCESS_STATUS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-attempts=3",
        "flow-weaver.behavior.print-fallback=true",
        "flow-weaver.frame.output-mode=SINGLE_LINE",
        "flow-weaver.frame.entry-separator=;",
        "flow-weaver.frame.pair-separator=:"
})
class OrderHandlerRetryTest {

    @MockBean
    private FlowWeaverResultHandler handler;

    @Autowired
    private OrderService orderService;

    @Autowired
    private FlowWeaverFrameProperties frameProperties;

    @Autowired
    private FlowWeaverBehaviorProperties behaviorProperties;

    @Autowired
    private FlowWeaverTemplateResolver templateResolver;

    private final List<FlowWeaverResponse> captured = new CopyOnWriteArrayList<>();
    private final AtomicInteger attempts = new AtomicInteger();

    private Logger logger;
    private SafeListAppender appender;
    private CountDownLatch latch;
    private LoggingFlowWeaverResultHandler delegate;

    @BeforeEach
    void setUp() {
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
    void tearDown() {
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

        assertEquals("UP", orderService.health());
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

        assertEquals("UP", orderService.health());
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

        assertEquals("UP", orderService.health());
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

        assertEquals("UP", orderService.health());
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
            int attempt = attempts.incrementAndGet();
            FlowWeaverResponse rs = invocation.getArgument(0);
            latch.countDown();
            delegate.handle(rs);
            return null;
        }).when(handler).handle(any(FlowWeaverResponse.class));

        assertEquals("UP", orderService.health());
        await();

        assertEquals(2, attempts.get());
        assertEquals(OutputMode.DUAL_LINE, frameProperties.getOutputMode());
        assertEquals("|", frameProperties.getEntrySeparator());
        assertEquals("=", frameProperties.getPairSeparator());
    }

    private void await() {
        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS), "No se completaron los intentos esperados");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrumpido mientras se esperaban los intentos", e);
        }
    }

    private void awaitFallbackLog() {
        for (int i = 0; i < 50; i++) {
            if (loggedMessages().stream().anyMatch(message -> message.contains(" - Flow Weaver Result("))) {
                return;
            }
            waitBriefly();
        }
        assertTrue(loggedMessages().stream().anyMatch(message -> message.contains(" - Flow Weaver Result(")),
                "No se emitió la traza por default");
    }

    private void waitBriefly() {
        try {
            Thread.sleep(20);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private List<String> loggedMessages() {
        return appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }
}
