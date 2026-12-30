package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.hl7.fhir.utilities.json.model.JsonArray;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.json.parser.JsonParser;
import org.hl7.fhir.utilities.validation.ValidationMessage;
import org.hl7.fhir.utilities.validation.ValidationMessage.IssueSeverity;
import org.hl7.fhir.utilities.validation.ValidationMessage.IssueType;
import org.hl7.fhir.utilities.validation.ValidationMessage.Source;
import org.junit.jupiter.api.Test;

/**
 * A reused validation gives the resource its signposts again (the validator's record of the profiles it validated
 * each element against), as the qa page lists them from there
 */
class RapidoSignpostsTest {

  private static ValidationMessage signpost(String path, String profile) {
    ValidationMessage vm = new ValidationMessage(Source.InstanceValidator, IssueType.INFORMATIONAL, path, "Validate resource against profile " + profile, IssueSeverity.INFORMATION);
    vm.setSignpost(true);
    return vm;
  }

  /** what Rapido saves goes through its JSON file */
  private static JsonArray roundTrip(JsonArray a) throws IOException {
    JsonObject o = new JsonObject();
    o.add("a", a);
    return JsonParser.parseObject(JsonParser.compose(o)).getJsonArray("a");
  }

  @Test
  void signpostsComeBack() throws IOException {
    ValidationMessage onRoot = signpost("Patient", "http://x/p1");
    ValidationMessage onName = signpost("Patient.name[0]", "http://x/p2");
    // one the validator recorded without reporting it (e.g. from a slice it tried)
    ValidationMessage unreported = signpost("Patient.name[0].family", "http://x/p3");
    List<ValidationMessage> errs = new ArrayList<>(List.of(new ValidationMessage(Source.InstanceValidator, IssueType.CODEINVALID, "Patient.id", "x", IssueSeverity.ERROR), onRoot, onName));
    JsonArray rec = RapidoTracker.recordSignposts(List.of(onRoot, onName, unreported), errs);

    // the next build: the messages restored
    List<ValidationMessage> restored = new ArrayList<>();
    for (ValidationMessage vm : errs) {
      restored.add(RapidoTracker.readMessage(RapidoTracker.writeMessage(vm)));
    }
    List<ValidationMessage> back = RapidoTracker.restoreSignposts(roundTrip(rec), restored);
    assertNotNull(back);
    assertEquals(3, back.size());
    // a reported message comes back as the same object, as in a complete build
    assertSame(restored.get(1), back.get(0));
    assertSame(restored.get(2), back.get(1));
    assertEquals(unreported.getMessage(), back.get(2).getMessage());
    assertEquals(unreported.getLocation(), back.get(2).getLocation());
    assertTrue(back.get(2).isSignpost());
  }

  @Test
  void signpostsThatCantComeBack() {
    ValidationMessage onFamily = signpost("Patient.name[0].family", "http://x/p1");
    JsonArray rec = RapidoTracker.recordSignposts(List.of(onFamily), List.of(onFamily));
    // the messages aren't the same
    assertNull(RapidoTracker.restoreSignposts(rec, List.of()));
    // what is there isn't a signpost
    assertNull(RapidoTracker.restoreSignposts(rec, List.of(new ValidationMessage(Source.InstanceValidator, IssueType.CODEINVALID, "Patient.id", "x", IssueSeverity.ERROR))));
    // a damaged record
    JsonArray damaged = new JsonArray();
    damaged.add("x");
    assertNull(RapidoTracker.restoreSignposts(damaged, List.of(onFamily)));
    // a record from before signposts were kept
    assertNull(RapidoTracker.restoreSignposts(null, List.of(onFamily)));
    // nothing to give back
    List<ValidationMessage> none = RapidoTracker.restoreSignposts(RapidoTracker.recordSignposts(List.of(), List.of(onFamily)), List.of(onFamily));
    assertNotNull(none);
    assertTrue(none.isEmpty());
  }
}
