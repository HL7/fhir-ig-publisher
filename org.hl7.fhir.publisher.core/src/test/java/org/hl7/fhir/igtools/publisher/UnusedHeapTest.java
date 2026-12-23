package org.hl7.fhir.igtools.publisher;

import com.sun.management.HotSpotDiagnosticMXBean;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnusedHeapTest {

  private static final int MB = 1024 * 1024;

  @Test
  void theHeapThatIsNotInUseIsGivenBack() {
    Assumptions.assumeTrue(ManagementFactory.getGarbageCollectorMXBeans().stream().anyMatch(gc -> gc.getName().startsWith("G1")), "only for G1");
    List<byte[]> data = new ArrayList<>();
    for (int i = 0; i < 600; i++) {
      data.add(new byte[MB / 4]);
    }
    long before = Runtime.getRuntime().totalMemory();
    data.clear();

    try (UnusedHeap unused = UnusedHeap.release()) {
      Runtime runtime = Runtime.getRuntime();
      long used = runtime.totalMemory() - runtime.freeMemory();
      long total = runtime.totalMemory();
      assertTrue(total < before, () -> "heap was " + before / MB + "MB, is " + total / MB + "MB");
      assertTrue(total <= used * 1.25 + 64 * MB, () -> "heap is " + total / MB + "MB for " + used / MB + "MB in use");
    }
  }

  @Test
  void theJvmGoesBackToItsOwnSettings() {
    HotSpotDiagnosticMXBean jvm = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
    String min = jvm.getVMOption("MinHeapFreeRatio").getValue();
    String max = jvm.getVMOption("MaxHeapFreeRatio").getValue();

    try (UnusedHeap unused = UnusedHeap.release()) {
      assertEquals("10", jvm.getVMOption("MaxHeapFreeRatio").getValue());
    }

    assertEquals(min, jvm.getVMOption("MinHeapFreeRatio").getValue());
    assertEquals(max, jvm.getVMOption("MaxHeapFreeRatio").getValue());
  }
}
