package org.hl7.fhir.igtools.publisher;

import java.net.URI;
import java.util.Map;
import java.util.function.Function;

import org.hl7.fhir.utilities.Utilities;
import org.hl7.fhir.utilities.http.ManagedWebAccess;
import org.hl7.fhir.utilities.json.model.JsonArray;
import org.hl7.fhir.utilities.json.model.JsonElement;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.json.parser.JsonParser;
import org.hl7.fhir.utilities.settings.ServerDetailsPOJO;

/**
 * tx.fhir.org refuses a code system it supports itself - LOINC, SNOMED CT, UCUM, the code systems of
 * fhir.tx.support... - sent as a tx-resource, unless the client is logged in as a user with the
 * role 'upload-special-code-systems'. The IGs that need to send one are listed in the IG registry's
 * igs-with-special-codesystems.json. When the IG being built is one of them, the publisher sends
 * the server the token in the environment variable for that server (TOKEN_VARIABLES): only then,
 * and only to that server.
 */
public class SpecialCodeSystemsAccess {

  public static final String LIST_URL = "https://raw.githubusercontent.com/FHIR/ig-registry/refs/heads/master/igs-with-special-codesystems.json";

  /** The servers a token is sent to (by host), and the environment variable that holds it for each */
  public static final Map<String, String> TOKEN_VARIABLES = Map.of("tx.fhir.org", "FHIR_TX_TOKEN_TX_FHIR_ORG");

  public interface ListSource {
    JsonObject fetch() throws Exception;
  }

  /** The environment variable that holds the token for this terminology server, or null if there is none for it */
  public static String tokenVariable(String txServer) {
    if (Utilities.noString(txServer)) {
      return null;
    }
    try {
      String host = new URI(txServer).getHost();
      return host == null ? null : TOKEN_VARIABLES.get(host.toLowerCase());
    } catch (Exception e) {
      return null;
    }
  }

  /** Whether the list names the package (its package-id-list is of objects, each {package-id: repository}) */
  public static boolean isListed(JsonObject list, String packageId) {
    if (list == null || Utilities.noString(packageId)) {
      return false;
    }
    JsonArray ids = list.getJsonArray("package-id-list");
    if (ids == null) {
      return false;
    }
    for (JsonElement e : ids) {
      if (e instanceof JsonObject && ((JsonObject) e).has(packageId)) {
        return true;
      }
    }
    return false;
  }

  /**
   * If the IG (packageId) may send code systems the terminology server supports itself, send the
   * server the token for it. Call before connecting to the server.
   *
   * @return what happened, for the log, or null if there's nothing to say (the server has no token
   *   variable, or the IG isn't listed)
   */
  public static String apply(String packageId, String txServer, Function<String, String> environment, ListSource listSource) {
    String variable = tokenVariable(txServer);
    if (variable == null || Utilities.noString(packageId)) {
      return null;
    }
    JsonObject list;
    try {
      list = listSource.fetch();
    } catch (Exception e) {
      return "Unable to read the list of IGs that may send special code systems (" + LIST_URL + "): " + e.getMessage();
    }
    if (!isListed(list, packageId)) {
      return null;
    }
    String token = environment.apply(variable);
    String host = URI.create(txServer).getHost();
    if (Utilities.noString(token)) {
      return "The IG " + packageId + " may send code systems that " + host + " supports itself, but there's no token in the environment variable " +
        variable + ": the server will refuse them";
    }
    ManagedWebAccess.prependServerDetails(ServerDetailsPOJO.builder()
      .url("https://" + host).type("fhir").authenticationType("token").token(token.trim()).build());
    return "The IG " + packageId + " may send code systems that " + host + " supports itself: sending it the token in " + variable;
  }

  /** apply, with the real environment and list */
  public static String apply(String packageId, String txServer) {
    return apply(packageId, txServer, System::getenv, () -> JsonParser.parseObjectFromUrl(LIST_URL));
  }
}
