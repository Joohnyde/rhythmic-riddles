package com.cevapinxile.cestereg.api.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.cevapinxile.cestereg.common.cancellation.CancelableRequestRegistry;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class CancelableAspectTest {

  @Spy private CancelableRequestRegistry registry = new CancelableRequestRegistry();
  @Mock private HttpServletRequest request;
  @Mock private ProceedingJoinPoint point;
  @InjectMocks private CancelableAspect aspect;

  @ParameterizedTest
  @CsvSource({
    ",400",
    "not-a-uuid,422",
    "550e8400-e29b-41d4-a716-446655440000,422",
    "01890000-0000-7000-8000-000000000000,422"
  })
  void rejectsMissingOrInvalidRequestId(final String header, final int status) throws Throwable {
    when(request.getHeader("X-Request-ID")).thenReturn(header);

    assertEquals(status, execute());

    verify(point, never()).proceed();
  }

  @Test
  void skipsRequestCanceledBeforeItArrived() throws Throwable {
    final UUID id = givenRequestId();
    registry.cancel(id);

    assertEquals(204, execute());

    verify(point, never()).proceed();
  }

  @Test
  void cancelInterruptsRunningRequestAndClearsTheThread() throws Throwable {
    final UUID id = givenRequestId();
    final AtomicBoolean interrupted = new AtomicBoolean();
    when(point.proceed())
        .thenAnswer(call -> {
          registry.cancel(id);
          interrupted.set(Thread.currentThread().isInterrupted());
          return ResponseEntity.ok().build();
        });

    assertEquals(204, execute());

    assertTrue(interrupted.get());
    assertFalse(Thread.currentThread().isInterrupted());
    verify(registry).unregister(eq(id), any());
  }

  private int execute() throws Throwable {
    return ((ResponseEntity<?>) aspect.execute(point, null)).getStatusCode().value();
  }

  private UUID givenRequestId() {
    final UUID id =
        new UUID(
            System.currentTimeMillis() << 16 | 0x7000, UUID.randomUUID().getLeastSignificantBits());
    when(request.getHeader("X-Request-ID")).thenReturn(id.toString());
    return id;
  }
}
