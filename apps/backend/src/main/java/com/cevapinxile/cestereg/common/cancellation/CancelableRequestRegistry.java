/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.common.cancellation;

import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.FutureTask;
import org.springframework.stereotype.Component;

/**
 * Tracks running cancelable requests, and recent cancellations that may arrive before their
 * request.
 *
 * @author denijal
 */
@Component
public class CancelableRequestRegistry {

  private static final Duration DURATION_STALE_REQUEST = Duration.ofSeconds(30);
  private static final Duration DURATION_CACHE_RETENTION = Duration.ofMinutes(1);

  private final Map<UUID, FutureTask<?>> active = new HashMap<>();

  private final Set<UUID> cancelled =
      Collections.newSetFromMap(
          Caffeine.newBuilder()
              .expireAfterWrite(DURATION_CACHE_RETENTION)
              .<UUID, Boolean>build()
              .asMap());

  private void validateRequestAge(final UUID uuid) throws InvalidArgumentException {
    if (uuid.version() != 7) {
      throw new InvalidArgumentException("Request ID must be a UUIDv7");
    }

    final Duration requestAge =
        Duration.between(Instant.ofEpochMilli(uuid.getMostSignificantBits() >>> 16), Instant.now());

    if (requestAge.abs().compareTo(DURATION_STALE_REQUEST) > 0) {
      throw new InvalidArgumentException("Request ID is too old or from the future");
    }
  }

  public synchronized void register(final UUID id, final FutureTask<?> task)
      throws InvalidArgumentException {

    validateRequestAge(id);

    if (cancelled.contains(id)) {
      throw new CancellationException();
    }

    if (active.putIfAbsent(id, task) != null) {
      throw new InvalidArgumentException("Request ID is already in use");
    }
  }

  public synchronized void unregister(final UUID id, final FutureTask<?> task) {
    active.remove(id, task);
  }

  public void cancel(final UUID id) {
    final FutureTask<?> task;

    synchronized (this) {
      cancelled.add(id);
      task = active.get(id);
    }

    if (task != null) {
      task.cancel(true);
    }
  }
}
