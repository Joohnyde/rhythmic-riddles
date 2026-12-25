/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.cevapinxile.cestereg.common.cancellation;

/**
 * @author denijal
 */
import java.util.concurrent.CancellationException;

public final class CancellationUtils {

  private CancellationUtils() {}

  public static void checkCancellation() {
    if (Thread.currentThread().isInterrupted()) {
      throw new CancellationException();
    }
  }
}
