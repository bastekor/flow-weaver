package mx.bastekor.flowweaver.functional.events.external_event_bridge.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class IncomingEvent {

    private String eventId;
    private String payload;
    private String source;
    private Map<String, String> metadata;
}
