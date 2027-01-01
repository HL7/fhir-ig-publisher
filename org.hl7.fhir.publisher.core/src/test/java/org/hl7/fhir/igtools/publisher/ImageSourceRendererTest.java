package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hl7.fhir.utilities.FileUtilities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImageSourceRendererTest {

  @TempDir
  Path temp;

  @Test
  void prefixesIdsAndWhatRefersToThem() {
    String svg = "<svg><defs><filter id=\"fhqk\"/></defs>"
        + "<g class=\"entity\" id=\"ent0002\"/><g class=\"link\" data-entity-1=\"ent0002\" data-entity-2=\"ent0003\" id=\"lnk6\">"
        + "<path id=\"A-to-B\" filter=\"url(#fhqk)\"/><a href=\"#ent0002\"/><a href=\"https://example.org/#x\"/></g>"
        + "<g data-entity-uid=\"part1\" id=\"part1-head\"/></svg>";
    String out = ImageSourceRenderer.uniqueIds(svg, "my diagram_001");
    assertEquals("<svg><defs><filter id=\"my_diagram_001-fhqk\"/></defs>"
        + "<g class=\"entity\" id=\"my_diagram_001-ent0002\"/><g class=\"link\" data-entity-1=\"my_diagram_001-ent0002\" data-entity-2=\"my_diagram_001-ent0003\" id=\"my_diagram_001-lnk6\">"
        + "<path id=\"my_diagram_001-A-to-B\" filter=\"url(#my_diagram_001-fhqk)\"/><a href=\"#my_diagram_001-ent0002\"/><a href=\"https://example.org/#x\"/></g>"
        + "<g data-entity-uid=\"my_diagram_001-part1\" id=\"my_diagram_001-part1-head\"/></svg>", out);
  }

  @Test
  void prefixesTheIdsInAriaReferences() {
    String svg = "<svg aria-labelledby=\"title cap page-heading\" aria-describedby=\"\"><title id=\"title\"/><text id=\"cap\"/></svg>";
    assertEquals("<svg aria-labelledby=\"d-title d-cap page-heading\" aria-describedby=\"\"><title id=\"d-title\"/><text id=\"d-cap\"/></svg>",
        ImageSourceRenderer.uniqueIds(svg, "d"));
  }

  @Test
  void twoDiagramsShareNoIds() throws IOException {
    File dir = temp.toFile();
    FileUtilities.stringToFile("@startuml one\nclass A\nclass B\nA --> B\n@enduml\n", new File(dir, "one.puml"));
    FileUtilities.stringToFile("@startuml two\nclass A\nclass B\nA --> B\n@enduml\n", new File(dir, "two.puml"));
    FileUtilities.stringToFile("@startuml three\nAlice -> Bob : hello\n@enduml\n@startuml\nAlice -> Bob : again\n@enduml\n", new File(dir, "seq.puml"));
    ImageSourceRenderer.initPlantUmlSecurity();
    List<ImageSourceRenderer.ImageIssue> issues = new ArrayList<>();
    List<ImageSourceRenderer.RenderedImage> images = new ImageSourceRenderer().render(List.of(dir.getAbsolutePath()), issues);
    assertTrue(issues.isEmpty(), issues.isEmpty() ? "" : issues.get(0).getMessage());
    assertEquals(4, images.size());
    Set<String> seen = new HashSet<>();
    Pattern id = Pattern.compile(" id=\"([^\"]+)\"");
    for (ImageSourceRenderer.RenderedImage image : images) {
      String svg = new String(image.getContent(), StandardCharsets.UTF_8);
      Matcher m = id.matcher(svg);
      while (m.find()) {
        assertTrue(seen.add(m.group(1)), "id "+m.group(1)+" in "+image.getName()+" is also in another diagram");
      }
    }
    assertFalse(seen.isEmpty());
  }
}
