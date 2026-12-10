package mx.bastekor.flowweaver.context;

import lombok.Getter;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.BUSINESS_LOG_PREFIX;
import static org.apache.commons.lang3.StringUtils.isBlank;

public class ThreadContainer {

    @Getter
    private final String id;
    @Getter
    private final String name;
    @Getter
    private final String correlationId;
    @Getter
    private final boolean explicit;
    private final AtomicInteger depth;
    private final Map<String, BusinessLogContainer> businessLogs;

    public ThreadContainer() {
        this(null, false);
    }

    public ThreadContainer(final String correlationId, final boolean explicit) {
        this(correlationId, Thread.currentThread().getName(), explicit);
    }

    public ThreadContainer(final String correlationId, final String originThreadName, final boolean explicit) {
        this.id = UUID.randomUUID().toString();
        this.name = isBlank(originThreadName) ? Thread.currentThread().getName() : originThreadName;
        this.correlationId = isBlank(correlationId) ? UUID.randomUUID().toString() : correlationId;
        this.explicit = explicit;
        this.depth = new AtomicInteger(explicit ? 1 : 0);
        this.businessLogs = new ConcurrentHashMap<>();
    }

    int incrementDepth() {
        return depth.incrementAndGet();
    }

    int decrementDepth() {
        return depth.updateAndGet(current -> current > 0 ? current - 1 : 0);
    }

    public void addBusinessLogContainer(final BusinessLogContainer businessLogContainer) {
        businessLogs.put(businessLogContainer.getId(), businessLogContainer);
    }

    /**
     * Obtiene el objeto {@link BusinessLogContainer} mediante el {@code code} recibido.
     * Busca entre los values y devuelve el primero que encuentre. El orden de iteración
     * no está garantizado, por lo que no debe interpretarse como el más reciente.
     */
    public Optional<BusinessLogContainer> getBusinessLogContainer(final String code) {
        return businessLogs.values()
                .stream()
                .filter(bl -> code.equals(bl.getCode()))
                .findFirst();
    }

    /**
     * Método encargado de buscar el {@code BusinessLogContainer} por defecto que es el
     * único que inicia con el {@code BusinessLog.code} por el prefijo "BL#".
     */
    public Optional<BusinessLogContainer> getBusinessLogContainerDefault() {
        return businessLogs.values()
                .stream()
                .filter(bl -> bl.getCode().startsWith(BUSINESS_LOG_PREFIX))
                .reduce((first, second) -> second);
    }

    public List<BusinessLogContainer> getAllBusinessLogContainer() {
        return List.copyOf(businessLogs.values());
    }

    /**
     * Borra el BusinessLogContainer por code (compatibilidad con API actual).
     * Si hay varios con el mismo code elimina el primero que encuentre; no se garantiza cuál.
     */
    public void clearBusinessLogContainer(final String code) {
        businessLogs.values()
                .stream()
                .filter(bl -> code.equals(bl.getCode()))
                .findFirst()
                .ifPresent(bl -> businessLogs.remove(bl.getId()));
    }
}