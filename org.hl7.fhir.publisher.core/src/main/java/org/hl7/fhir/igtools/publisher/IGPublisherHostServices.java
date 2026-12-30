package org.hl7.fhir.igtools.publisher;

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.NotImplementedException;
import org.hl7.fhir.exceptions.FHIRException;
import org.hl7.fhir.exceptions.PathEngineException;
import org.hl7.fhir.model.Base;
import org.hl7.fhir.standalone.context.SimpleWorkerContext;
import org.hl7.fhir.services.elementmodel.Element;
import org.hl7.fhir.services.fhirpath.BaseHostServices;
import org.hl7.fhir.services.fhirpath.FHIRPathEngine;
import org.hl7.fhir.services.fhirpath.TypeDetails;
import org.hl7.fhir.services.liquid.GlobalObject;
import org.hl7.fhir.services.fhirpath.ExpressionNode.CollectionStatus;
import org.hl7.fhir.model.core.*;
import org.hl7.fhir.utilities.Utilities;
import org.hl7.fhir.utilities.fhirpath.FHIRPathConstantEvaluationMode;

public class IGPublisherHostServices extends BaseHostServices {
  
  private IGKnowledgeProvider igpkp;
  private List<FetchedFile> fileList = new ArrayList<FetchedFile>();
  private SimpleWorkerContext context;
  private DateTimeType dt;
  private DateType dtD;
  private StringType pathToSpec;
  
  public IGPublisherHostServices(IGKnowledgeProvider igpkp, List<FetchedFile> fileList,
                                 SimpleWorkerContext context, DateTimeType dt, DateType dtD, StringType pathToSpec) {
    super(context);
    this.igpkp = igpkp;
    this.fileList = fileList;
    this.context = context;
    this.dt = dt;
    this.dtD = dtD;
    this.pathToSpec = pathToSpec;
  }
  
  @Override
  public List<Base> resolveConstant(FHIRPathEngine engine, Object appContext, String name, FHIRPathConstantEvaluationMode mode) throws PathEngineException {
    if ("Globals".equals(name)) {
      List<Base> list = new ArrayList<Base>();
      list.add(new GlobalObject(dt, dtD, pathToSpec));
      return list;
    } else {
      return new ArrayList<>();
    }
  }

  @Override
  public TypeDetails resolveConstantType(FHIRPathEngine engine, Object appContext, String name, FHIRPathConstantEvaluationMode mode) throws PathEngineException {
    if ("Globals".equals(name)) {
      return new TypeDetails(CollectionStatus.SINGLETON, "GlobalObject");
    } else {
      return null; // whatever it is, we don't know about it.
    }
  }

  @Override
  public boolean paramIsType(String name, int index) {
    return false;
  }
  
  @Override
  public boolean log(String argument, List<Base> focus) {
    return false;
  }

  @Override
  public Base resolveReference(FHIRPathEngine engine, Object appContext, String url, Identifier identifier, Base refContext) {
    if (Utilities.isAbsoluteUrl(url)) {
      if (url.startsWith(igpkp.getCanonical())) {
        url = url.substring(igpkp.getCanonical().length());
        if (url.startsWith("/")) {
          url = url.substring(1);
        }
      } else
        return null;;
    }
    for (FetchedFile f : fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.getElement() != null && url.equals(r.fhirType()+"/"+r.getId())) {
          return r.getElement();
        }
      }
    }
    return null;
  }

  /**
   * Not called: these services are only given to the validator, and the validator answers conformsTo() itself, on
   * the frame (and so the session) of the validation that is evaluating the expression - see
   * InstanceValidator.ValidatorHostServices.conformsToProfile(). If the publisher ever evaluates conformsTo() on an
   * engine of its own with these services, this needs to validate on the publisher's session
   */
  @Override
  public boolean conformsToProfile(FHIRPathEngine engine, Object appContext, Base item, String url) throws FHIRException {
    throw new NotImplementedException("conformsTo() is answered by the validator, not by IGPublisherHostServices");
  }

  @Override
  public ValueSet resolveValueSet(FHIRPathEngine engine, Object appContext, String url) {
    throw new NotImplementedException("Not done yet (IGPublisherHostServices.resolveValueSet)"); // cause I don't know when we 'd need to do this
  }

  @Override
  public Base findContainingResource(Object appContext, Base item) {
    if (item instanceof Element element) {
      while (element != null && !element.isResource()) {
        element = element.getParent();
      }
      if (element != null) {
        return element;
      }
    }
    if (item instanceof Resource) {
      return item;
    }
    // now it gets hard
    return null; // for now
  }

}