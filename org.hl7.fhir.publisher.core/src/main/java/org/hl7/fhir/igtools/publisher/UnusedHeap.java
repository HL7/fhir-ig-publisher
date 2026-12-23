package org.hl7.fhir.igtools.publisher;

import com.sun.management.HotSpotDiagnosticMXBean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.management.ManagementFactory;

/**
 * Gives the heap that isn't in use back to the operating system. After a normal garbage collection the JVM keeps up to
 * 70% of the heap free for itself, so that memory isn't there for another process, such as Jekyll
 */
public class UnusedHeap {
  private static final Logger log = LoggerFactory.getLogger(UnusedHeap.class);

  private static final String MIN_FREE = "MinHeapFreeRatio";
  private static final String MAX_FREE = "MaxHeapFreeRatio";
  private static final int KEEP_FREE_PERCENT = 10;

  private UnusedHeap() {
  }

  /**
   * One full garbage collection, that leaves only a little of the heap free. The JVM's settings are only changed for
   * that collection: after it, the heap grows again as it is needed. A JVM that doesn't have the settings does a
   * normal collection
   */
  public static void release() {
    HotSpotDiagnosticMXBean jvm = null;
    int minFree = 0;
    int maxFree = 0;
    try {
      jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
      minFree = Integer.parseInt(jvm.getVMOption(MIN_FREE).getValue());
      maxFree = Integer.parseInt(jvm.getVMOption(MAX_FREE).getValue());
      // the JVM requires min <= max at all times
      jvm.setVMOption(MIN_FREE, Integer.toString(Math.min(minFree, KEEP_FREE_PERCENT)));
      jvm.setVMOption(MAX_FREE, Integer.toString(Math.min(maxFree, KEEP_FREE_PERCENT)));
    } catch (Exception | LinkageError e) {
      log.debug("Can't set how much of the heap the JVM keeps free", e);
    }
    System.gc();
    if (maxFree > 0) {
      jvm.setVMOption(MAX_FREE, Integer.toString(maxFree));
      jvm.setVMOption(MIN_FREE, Integer.toString(minFree));
    }
  }
}
