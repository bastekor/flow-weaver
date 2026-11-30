package mx.bastekor.flowweaver.functional.events.external_event_bridge.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NormalizedEvent {

    private String eventId;
    private String payload;
    private String tags;
}
