package com.github.irybov.service.domain;

import java.util.concurrent.atomic.AtomicReference;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ActiveImpl {
    private final AtomicReference<ImplMode> current;

    public ActiveImpl(@Value("${bean.service-impl}") ImplMode initial) {
        this.current = new AtomicReference<>(initial);
    }

    public ImplMode get() {
        return current.get();
    }

    public void set(ImplMode mode) {
        current.set(Objects.requireNonNull(mode, "mode"));
    }
}
