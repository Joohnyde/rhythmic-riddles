/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.api.support;

import static com.cevapinxile.cestereg.api.support.ApiErrorResponses.handleApiException;

import com.cevapinxile.cestereg.common.cancellation.Cancelable;
import com.cevapinxile.cestereg.common.cancellation.CancelableRequestRegistry;
import com.cevapinxile.cestereg.common.exception.DerivedException;
import com.cevapinxile.cestereg.common.exception.InvalidArgumentException;
import com.cevapinxile.cestereg.common.exception.MissingArgumentException;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.UndeclaredThrowableException;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Runs {@link Cancelable} controller methods as tasks that can be canceled by their request ID.
 *
 * @author denijal
 */
@Aspect
@Component
public class CancelableAspect {

  private static final Logger LOG = LoggerFactory.getLogger(CancelableAspect.class);

  @Autowired private CancelableRequestRegistry registry;

  @Autowired private HttpServletRequest request;

  @Around("@annotation(cancelable)")
  public Object execute(final ProceedingJoinPoint point, final Cancelable cancelable)
      throws Throwable {

    final FutureTask<Object> task =
        new FutureTask<>(() -> {
          try {
            return point.proceed();
          } catch (Exception | Error e) {
            throw e;
          } catch (Throwable t) {
            throw new UndeclaredThrowableException(t);
          }
        });

    UUID id = null;
    try {
      id = readRequestId();
      registry.register(id, task);
      task.run();
      return task.get();
    } catch (CancellationException e) {
      // The client has already moved on, so nobody reads this response
      return ResponseEntity.noContent().build();
    } catch (DerivedException | InterruptedException | ExecutionException e) {
      return handleApiException(LOG, e);
    } finally {
      registry.unregister(id, task);
      // A late cancellation must not leak into the next request on this thread
      Thread.interrupted();
    }
  }

  private UUID readRequestId() throws DerivedException {
    final String header = request.getHeader("X-Request-ID");
    if (StringUtils.isBlank(header)) {
      throw new MissingArgumentException("X-Request-ID header is missing");
    }
    try {
      return UUID.fromString(header);
    } catch (IllegalArgumentException e) {
      throw new InvalidArgumentException("X-Request-ID must be a UUIDv7");
    }
  }
}
