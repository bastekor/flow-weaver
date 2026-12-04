package mx.bastekor.flowweaver.functional.support;

import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import mx.bastekor.flowweaver.handler.LoggingFlowWeaverResultHandler;
import mx.bastekor.flowweaver.util.FlowWeaverTemplateResolver;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/**
 * Captura de los eventos entregados al handler. La entrega es asíncrona:
 * las subclases esperan a que {@code responses} alcance el número esperado.
 */
public abstract class AbstractTraceTest {

    @MockBean
    protected FlowWeaverResultHandler handler;

    @Autowired
    protected FlowWeaverFrameProperties frameProperties;

    @Autowired
    protected FlowWeaverTemplateResolver templateResolver;

    protected final List<FlowWeaverResponse> responses = new CopyOnWriteArrayList<>();
    protected final List<String> threads = new CopyOnWriteArrayList<>();

    protected LoggingFlowWeaverResultHandler delegate;

    @BeforeEach
    void baseSetUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        responses.clear();
        threads.clear();
        Mockito.reset(handler);
        delegate = new LoggingFlowWeaverResultHandler(frameProperties, templateResolver);
        doAnswer(invocation -> {
            FlowWeaverResponse rs = invocation.getArgument(0);
            responses.add(rs);
            threads.add(Thread.currentThread().getName());
            delegate.handle(rs);
            return null;
        }).when(handler).handle(any(FlowWeaverResponse.class));
    }

    protected void awaitResponses(int expected) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (responses.size() < expected && System.nanoTime() < deadline) {
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Interrumpido mientras se esperaban los eventos", e);
            }
        }
        assertTrue(responses.size() >= expected,
                "Se esperaban " + expected + " eventos y llegaron " + responses.size());
    }

    protected FlowWeaverResponse byCode(String code) {
        List<FlowWeaverResponse> found = byCodeAll(code);
        assertEquals(1, found.size(), code);
        return found.get(0);
    }

    protected List<FlowWeaverResponse> byCodeAll(String code) {
        return responses.stream()
                .filter(rs -> rs.getRequestDTO() != null && code.equals(rs.getRequestDTO().getCode()))
                .toList();
    }

    protected void assertAsyncThreads() {
        assertTrue(threads.stream().allMatch(name -> name.startsWith("flow-weaver-")),
                "Hubo entrega fuera del executor: " + threads);
    }
}
