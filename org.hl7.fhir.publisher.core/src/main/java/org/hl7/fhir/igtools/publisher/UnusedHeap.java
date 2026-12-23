package org.hl7.fhir.igtools.publisher;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.OperatingSystemMXBean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.management.ManagementFactory;

/**
 * Gives the heap that isn't in use back to the operating system, while another process (Jekyll) needs the memory.
 * After a normal garbage collection the JVM can keep more than half of the heap free for itself.
 * <p>
 * While this is open, the JVM is asked to keep little of the heap free: the heap still grows if this process needs it.
 * That is meant for the G1 collector, the default on all but the smallest machines. With others it can be no more than
 * a normal garbage collection
 */
public class UnusedHeap implements AutoCloseable {
  private static final Logger log = LoggerFactory.getLogger(UnusedHeap.class);

  private static final String MIN_FREE = "MinHeapFreeRatio";
  private static final String MAX_FREE = "MaxHeapFreeRatio";
  private static final int KEEP_FREE_PERCENT = 10;
  private static final int ROOMY_MACHINE = 3; // times the largest heap: what's left for Jekyll is twice that heap

  private HotSpotDiagnosticMXBean jvm;
  private int minFree;
  private int maxFree;

  private UnusedHeap(boolean keepLittleFree) {
    if (!keepLittleFree) {
      return;
    }
    try {
      HotSpotDiagnosticMXBean bean = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
      minFree = Integer.parseInt(bean.getVMOption(MIN_FREE).getValue());
      maxFree = Integer.parseInt(bean.getVMOption(MAX_FREE).getValue());
      jvm = bean;
      // the JVM refuses a minimum that is more than the maximum, so the minimum goes down first, and back up last
      jvm.setVMOption(MIN_FREE, Integer.toString(Math.min(minFree, KEEP_FREE_PERCENT)));
      jvm.setVMOption(MAX_FREE, Integer.toString(Math.min(maxFree, KEEP_FREE_PERCENT)));
    } catch (Exception | LinkageError e) {
      log.debug("Can't set how much of the heap the JVM keeps free", e);
    }
  }

  /** collects the garbage, and if this machine is short of memory, gives back most of what that leaves unused */
  public static UnusedHeap releaseIfMemoryIsShort() {
    return release(isMemoryShort(machineMemory(), Runtime.getRuntime().maxMemory()));
  }

  static UnusedHeap release(boolean memoryIsShort) {
    UnusedHeap res = new UnusedHeap(memoryIsShort);
    System.gc();
    return res;
  }

  static boolean isMemoryShort(long machineMemory, long maxHeap) {
    return machineMemory / ROOMY_MACHINE < maxHeap;
  }

  /** in a container with its own memory limit, that's the limit */
  static long machineMemory() {
    try {
      return ManagementFactory.getPlatformMXBean(OperatingSystemMXBean.class).getTotalMemorySize();
    } catch (Exception | LinkageError e) {
      log.debug("Can't find out how much memory this machine has", e);
      return Long.MAX_VALUE;
    }
  }

  /** the JVM goes back to its own settings */
  @Override
  public void close() {
    if (jvm != null) {
      try {
        jvm.setVMOption(MAX_FREE, Integer.toString(maxFree));
        jvm.setVMOption(MIN_FREE, Integer.toString(minFree));
      } catch (Exception e) {
        log.debug("Can't restore how much of the heap the JVM keeps free", e);
      }
    }
  }
}
