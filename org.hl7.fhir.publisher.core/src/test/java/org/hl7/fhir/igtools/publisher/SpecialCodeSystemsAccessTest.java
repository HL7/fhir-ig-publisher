package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.util.Map;
import java.util.stream.Stream;

import org.hl7.fhir.utilities.http.ManagedWebAccess;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.json.parser.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** the token for tx.fhir.org is sent only for an IG listed in igs-with-special-codesystems.json */
class SpecialCodeSystemsAccessTest {

  private static final String LIST = "{\"introduction\" : \"IGs allowed special code systems\", \"package-id-list\" : [" +
    "{\"hl7.fhir.uv.special\" : \"http://github.com/HL7/special\"}, {\"hl7.fhir.uv.other\" : \"http://github.com/HL7/other\"}]}";

  @AfterEach
  void restore() {
    ManagedWebAccess.loadFromFHIRSettings();
  }

  private static JsonObject list() throws Exception {
    return JsonParser.parseObject(LIST);
  }

  private static String authorization(String url) throws Exception {
    var provider = ManagedWebAccess.fhirAccessor().getHttpAuthHeaderProvider();
    URL u = new URL(url);
    return provider != null && provider.canProvideHeaders(u) ? provider.getHeaders(u).get("Authorization") : null;
  }

  static Stream<Arguments> servers() {
    return Stream.of(
      Arguments.of("http://tx.fhir.org", "FHIR_TX_TOKEN_TX_FHIR_ORG"),
      Arguments.of("https://tx.fhir.org/r4", "FHIR_TX_TOKEN_TX_FHIR_ORG"),
      Arguments.of("https://tx-dev.fhir.org", null),
      Arguments.of("http://localhost:3000", null),
      Arguments.of("n/a", null),
      Arguments.of(null, null));
  }

  @ParameterizedTest
  @MethodSource("servers")
  void theTokenVariableIsTheServers(String server, String variable) {
    assertEquals(variable, SpecialCodeSystemsAccess.tokenVariable(server));
  }

  @Test
  void listed() throws Exception {
    assertTrue(SpecialCodeSystemsAccess.isListed(list(), "hl7.fhir.uv.other"));
    assertFalse(SpecialCodeSystemsAccess.isListed(list(), "hl7.fhir.uv.ips"));
    assertFalse(SpecialCodeSystemsAccess.isListed(new JsonObject(), "hl7.fhir.uv.other"));
  }

  @Test
  void aListedIgSendsTheToken() throws Exception {
    String msg = SpecialCodeSystemsAccess.apply("hl7.fhir.uv.special", "http://tx.fhir.org",
      Map.of("FHIR_TX_TOKEN_TX_FHIR_ORG", "fhs_secret")::get, SpecialCodeSystemsAccessTest::list);
    assertTrue(msg.contains("FHIR_TX_TOKEN_TX_FHIR_ORG"), msg);
    assertFalse(msg.contains("fhs_secret"), msg);
    assertEquals("Bearer fhs_secret", authorization("https://tx.fhir.org/r4/CodeSystem/$validate-code"));
    assertNull(authorization("https://tx-dev.fhir.org/r4/metadata"));
  }

  @Test
  void anIgThatIsNotListedSendsNothing() throws Exception {
    assertNull(SpecialCodeSystemsAccess.apply("hl7.fhir.uv.ips", "http://tx.fhir.org",
      Map.of("FHIR_TX_TOKEN_TX_FHIR_ORG", "fhs_secret")::get, SpecialCodeSystemsAccessTest::list));
    assertNull(authorization("https://tx.fhir.org/r4/metadata"));
  }

  @Test
  void aListedIgWithNoTokenIsWarned() throws Exception {
    String msg = SpecialCodeSystemsAccess.apply("hl7.fhir.uv.special", "http://tx.fhir.org", name -> null, SpecialCodeSystemsAccessTest::list);
    assertTrue(msg.contains("no token"), msg);
    assertNull(authorization("https://tx.fhir.org/r4/metadata"));
  }

  @Test
  void anotherServerIsNotAsked() throws Exception {
    assertNull(SpecialCodeSystemsAccess.apply("hl7.fhir.uv.special", "https://tx-dev.fhir.org", name -> "fhs_secret", () -> {
      throw new AssertionError("the list is only read for a server with a token");
    }));
  }

  @Test
  void aListThatCanNotBeReadIsReported() {
    String msg = SpecialCodeSystemsAccess.apply("hl7.fhir.uv.special", "http://tx.fhir.org", name -> "fhs_secret", () -> {
      throw new java.io.IOException("offline");
    });
    assertTrue(msg.contains("offline"), msg);
  }
}
