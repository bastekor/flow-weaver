package mx.bastekor.flowweaver.context;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.AUDIT_TRAIL_PREFIX;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.BUSINESS_LOG_PREFIX;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.GROUP_CODE_PREFIX;
import static mx.bastekor.flowweaver.util.CodeGenerator.generate;
import static org.apache.commons.lang3.StringUtils.defaultIfBlank;

/**
 * Contexto para mantener la ejecución actual en cada thread.
 * Usa {@code InheritableThreadLocal} para los hilos hijo creados después de
 * iniciar la ejecución. Para pools ya existentes, {@code AsyncConfig} captura
 * un {@link Snapshot} y restaura el contexto con {@link #runWith(Snapshot, Runnable)}.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class FlowWeaverContext {

    private static final InheritableThreadLocal<ThreadContainer> CURRENT_THREAD_CONTAINER =
            new InheritableThreadLocal<>();

    @Getter
    public static final class Snapshot {
        private final String correlationId;
        private final String originThreadName;

        private Snapshot(final String correlationId, final String originThreadName) {
            this.correlationId = correlationId;
            this.originThreadName = originThreadName;
        }

    }

    /**
     * Agregar {@link ThreadContainer} al contexto actual
     *
     * @param threadContainer Objeto que representa el hilo actual
     */
    public static void setCurrentThreadContainer(final ThreadContainer threadContainer) {
        if (threadContainer == null) {
            clearCurrentThreadContainer();
            return;
        }
        CURRENT_THREAD_CONTAINER.set(threadContainer);
    }

    /**
     * Obtener ThreadContainer actual (crea uno si no existe)
     *
     * @return {@link ThreadContainer} actual.
     */
    public static ThreadContainer getCurrentThreadContainer() {
        ThreadContainer container = CURRENT_THREAD_CONTAINER.get();
        if (container == null) {
            container = new ThreadContainer();
            setCurrentThreadContainer(container);
        }
        return container;
    }

    public static ThreadContainer open(final String correlationId) {
        ThreadContainer existing = CURRENT_THREAD_CONTAINER.get();
        if (existing != null) {
            if (existing.isExplicit()) {
                existing.incrementDepth();
            }
            return existing;
        }
        ThreadContainer container = new ThreadContainer(correlationId, true);
        setCurrentThreadContainer(container);
        return container;
    }

    public static void close() {
        ThreadContainer container = CURRENT_THREAD_CONTAINER.get();
        if (container == null) {
            return;
        }
        if (!container.isExplicit()) {
            return;
        }
        int depth = container.decrementDepth();
        if (depth <= 0) {
            clearCurrentThreadContainer();
        }
    }

    public static Snapshot snapshot() {
        ThreadContainer container = CURRENT_THREAD_CONTAINER.get();
        if (container == null) {
            return null;
        }
        return new Snapshot(container.getCorrelationId(), container.getName());
    }

    public static void runWith(final Snapshot snapshot, final Runnable runnable) {
        if (runnable == null) {
            return;
        }
        if (snapshot == null) {
            runnable.run();
            return;
        }
        ThreadContainer previous = CURRENT_THREAD_CONTAINER.get();
        setCurrentThreadContainer(
                new ThreadContainer(snapshot.getCorrelationId(), snapshot.getOriginThreadName(), true));
        try {
            runnable.run();
        } finally {
            setCurrentThreadContainer(previous);
        }
    }

    /**
     * Limpiar ThreadContainer completo.
     */
    public static void clearCurrentThreadContainer() {
        if (CURRENT_THREAD_CONTAINER.get() != null) {
            CURRENT_THREAD_CONTAINER.remove();
        }
    }

    public static BusinessLogContainer assignBusinessLogContainer(final String entryGroup, final String entryCode) {

        ThreadContainer threadContainer = getCurrentThreadContainer();

        final String group = defaultIfBlank(entryGroup, generate(GROUP_CODE_PREFIX));
        final String code = defaultIfBlank(entryCode, generate(BUSINESS_LOG_PREFIX));

        if (code.startsWith(BUSINESS_LOG_PREFIX)) {
            // Buscar el "default" BL# y si no se encuentra, generar uno nuevo con default BL#
            return threadContainer.getBusinessLogContainerDefault()
                    .orElseGet(() -> createBusinessLogContainer(group, code));
        }
        // Si contiene el "code" de @BusinessLog o el "businessLogCode" de @AuditTrail
        // Buscar BusinessLogContainer en el pool por su "code", si no se encuentra creamos uno.
        return threadContainer.getBusinessLogContainer(code)
                .orElseGet(() -> createBusinessLogContainer(group, code));
    }

    private static BusinessLogContainer createBusinessLogContainer(final String group, final String code) {
        final ThreadContainer threadContainer = getCurrentThreadContainer();
        final BusinessLogContainer businessLogContainer = new BusinessLogContainer(threadContainer.getCorrelationId(), group, code);
        businessLogContainer.setOriginThreadName(threadContainer.getName());
        threadContainer.addBusinessLogContainer(businessLogContainer);
        return businessLogContainer;
    }

    public static AuditTrailContainer createAuditTrailContainer(final BusinessLogContainer businessLogContainer,
                                                                final String entryCode) {
        final String code = defaultIfBlank(entryCode, generate(AUDIT_TRAIL_PREFIX));
        final AuditTrailContainer auditTrailContainer = new AuditTrailContainer();
        auditTrailContainer.fillInFields(businessLogContainer.getGroup(), businessLogContainer.getCode(),
                businessLogContainer.getCorrelationId(), code);
        auditTrailContainer.setOriginThreadName(businessLogContainer.getOriginThreadName());
        return auditTrailContainer;
    }

    /**
     * @param code Código del BusinessLog que se desea limpiar.
     */
    public static void clearBusinessLogContainer(final String code) {
        ThreadContainer threadContainer = CURRENT_THREAD_CONTAINER.get();
        if (threadContainer == null) {
            return;
        }
        threadContainer.getBusinessLogContainer(code)
                .ifPresent(businessLogContainer -> {
                    threadContainer.clearBusinessLogContainer(code);
                    if (threadContainer.getAllBusinessLogContainer().isEmpty() && !threadContainer.isExplicit()) {
                        clearCurrentThreadContainer();
                    }
                });
    }

    public static boolean peekThreadContainerExists() {
        return CURRENT_THREAD_CONTAINER.get() != null;
    }
}