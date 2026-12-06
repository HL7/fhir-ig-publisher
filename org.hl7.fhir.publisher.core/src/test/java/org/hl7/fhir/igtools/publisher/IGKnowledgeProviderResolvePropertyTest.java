package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;

import org.hl7.fhir.model.core.ElementDefinition;
import org.hl7.fhir.model.core.StructureDefinition;
import org.hl7.fhir.model.core.StructureDefinition.TypeDerivationRule;
import org.hl7.fhir.services.context.IWorkerContext;
import org.hl7.fhir.services.elementmodel.Property;
import org.junit.jupiter.api.Test;

class IGKnowledgeProviderResolvePropertyTest {

  @Test
  void inheritedElementLinksToBaseTypeAnchor() throws Exception {
    StructureDefinition parent = model("Parent");
    StructureDefinition child = model("Child");
    IWorkerContext context = mock(IWorkerContext.class);
    when(context.fetchTypeDefinition("Parent")).thenReturn(parent);
    IGKnowledgeProvider provider = new IGKnowledgeProvider(context, "http://hl7.org/fhir", "http://example.org", null,
        new ArrayList<>(), false, null, new ArrayList<>(), null, new ArrayList<>(), null, null);

    assertEquals("StructureDefinition-Parent.html#Parent.foo",
        provider.resolveProperty(property(child, "Child.foo", "Parent.foo")));
    assertEquals("StructureDefinition-Child.html#Child.bar",
        provider.resolveProperty(property(child, "Child.bar", "Child.bar")));
  }

  private StructureDefinition model(String name) {
    StructureDefinition sd = new StructureDefinition();
    sd.setDerivation(TypeDerivationRule.SPECIALIZATION);
    sd.setWebPath("StructureDefinition-" + name + ".html");
    return sd;
  }

  private Property property(StructureDefinition sd, String path, String basePath) {
    ElementDefinition ed = new ElementDefinition().setPath(path);
    ed.getBase().setPath(basePath);
    Property property = mock(Property.class);
    when(property.getDefinition()).thenReturn(ed);
    when(property.getStructure()).thenReturn(sd);
    return property;
  }
}
