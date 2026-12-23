package org.hl7.fhir.igtools.publisher;

import com.sun.management.HotSpotDiagnosticMXBean;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnusedHeapTest {

  private static final int MB = 1024 * 1024;

  @Test
  void theHeapThatIsNotInUseIsGivenBack() {
    Assumptions.assumeTrue(ManagementFactory.getGarbageCollectorMXBeans().stream().anyMatch(gc -> gc.getName().startsWith("G1")), "only for G1");
    List<byte[]> data = new ArrayList<>();
    for (int i = 0; i < 1000; i++) {
      data.add(new byte[MB / 4]);
    }
    long before = Runtime.getRuntime().totalMemory();
    data.subList(400, data.size()).clear(); // with 100MB in use, the JVM's own settings keep much more than what's allowed here

    try (UnusedHeap unused = UnusedHeap.release(true)) {
      Runtime runtime = Runtime.getRuntime();
      long used = runtime.totalMemory() - runtime.freeMemory();
      long total = runtime.totalMemory();
      assertTrue(total < before, () -> "heap was " + before / MB + "MB, is " + total / MB + "MB");
      assertTrue(total <= used * 1.25 + 64 * MB, () -> "heap is " + total / MB + "MB for " + used / MB + "MB in use");
    }
    assertEquals(400, data.size());
  }

  @Test
  void theJvmGoesBackToItsOwnSettings() {
    HotSpotDiagnosticMXBean jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
    String min = jvm.getVMOption("MinHeapFreeRatio").getValue();
    String max = jvm.getVMOption("MaxHeapFreeRatio").getValue();

    try (UnusedHeap unused = UnusedHeap.release(true)) {
      assertEquals("10", jvm.getVMOption("MaxHeapFreeRatio").getValue());
    }

    assertEquals(min, jvm.getVMOption("MinHeapFreeRatio").getValue());
    assertEquals(max, jvm.getVMOption("MaxHeapFreeRatio").getValue());
  }

  @Test
  void theHeapIsLeftAloneOnAMachineWithEnoughMemory() {
    HotSpotDiagnosticMXBean jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
    String max = jvm.getVMOption("MaxHeapFreeRatio").getValue();

    try (UnusedHeap unused = UnusedHeap.release(false)) {
      assertEquals(max, jvm.getVMOption("MaxHeapFreeRatio").getValue());
    }
  }

  @Test
  void memoryIsShortWhenTheHeapCanTakeMoreThanAThirdOfIt() {
    long gb = 1024L * MB;
    assertTrue(UnusedHeap.isMemoryShort(16 * gb, 8 * gb));
    assertFalse(UnusedHeap.isMemoryShort(64 * gb, 8 * gb));
    assertFalse(UnusedHeap.isMemoryShort(24 * gb, 8 * gb));
  }

  @Test
  void theMemoryOfThisMachineIsKnown() {
    long memory = UnusedHeap.machineMemory();
    assertTrue(memory > 256L * MB && memory < Long.MAX_VALUE, () -> "memory is " + memory);
  }

  @Test
  void theDecisionUsesTheMemoryOfThisMachineAndTheLargestHeap() {
    boolean memoryIsShort = UnusedHeap.isMemoryShort(UnusedHeap.machineMemory(), Runtime.getRuntime().maxMemory());
    HotSpotDiagnosticMXBean jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
    String max = jvm.getVMOption("MaxHeapFreeRatio").getValue();

    try (UnusedHeap unused = UnusedHeap.releaseIfMemoryIsShort()) {
      assertEquals(memoryIsShort ? "10" : max, jvm.getVMOption("MaxHeapFreeRatio").getValue());
    }
  }
}
