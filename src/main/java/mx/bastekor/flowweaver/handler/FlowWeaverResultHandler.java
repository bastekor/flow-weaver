package mx.bastekor.flowweaver.handler;

import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.exception.FlowWeaverException;

public interface FlowWeaverResultHandler {

    /**
     * Método encargado de ejecutar cual sea que sea la lógica para procesamiento de datos "personalizada".
     * <p>
     * El contenido del objeto {@code FlowWeaverResponse} es el siguiente:
     * <ul>
     * <li>{@code getMethodDuration() } - Duración en "String" que tomó el método anotado en ejecutarse. </li>
     * <li>{@code getMappedDuration() } - Duración en "String" que tomó el mapeo de datos en flow-weaver. </li>
     * <li>{@code getRequestDTO() } - Objeto mapeado con los valores resueltos de las anotaciones. </li>
     * <li>{@code getFields() } - Mapa que aplana los campos en el objeto {@code RequestDTO} en posición "key=value".
     * Cabe mencionar que la propiedad "resolutions" mapa&lt;String, {@link mx.bastekor.flowweaver.resolver.ResolutionResult }&gt;
     * no se aplana ya que su objetivo es otro y este es ignorado, pero su uso directo es con las mismas "keys" del mapa fields.
     * </li>
     * </ul>
     *
     * @param rs Objeto con los valores "resueltos" finales.
     * @throws FlowWeaverException posible excepción a manejar.
     */
    void handle(FlowWeaverResponse rs) throws FlowWeaverException;
}