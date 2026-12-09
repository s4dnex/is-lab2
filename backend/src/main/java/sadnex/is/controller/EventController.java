package sadnex.is.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import sadnex.is.event.ChangeEventBroadcaster;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {
    private final ChangeEventBroadcaster broadcaster;

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe() {
        return broadcaster.subscribe();
    }
}
