package com.helios.ledger.support;

import com.helios.ledger.application.port.out.DomainEvent;
import com.helios.ledger.application.port.out.OutboxPort;

import java.util.ArrayList;
import java.util.List;

public class RecordingOutbox implements OutboxPort {

    private final List<DomainEvent> events = new ArrayList<>();

    @Override
    public void append(DomainEvent event) {
        events.add(event);
    }

    public List<DomainEvent> events() {
        return List.copyOf(events);
    }

    public void clear() {
        events.clear();
    }
}
