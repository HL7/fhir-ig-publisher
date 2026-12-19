package org.hl7.fhir.igtools.publisher;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.EdECPrivateKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.text.ParseException;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import lombok.Getter;
import lombok.Setter;
import org.apache.commons.codec.binary.Base64;
import org.hl7.fhir.services.context.IWorkerContext;
import org.hl7.fhir.standalone.context.SimpleWorkerContext;
import org.hl7.fhir.services.elementmodel.Element;
import org.hl7.fhir.services.elementmodel.Manager;
import org.hl7.fhir.model.core.DateTimeType;
import org.hl7.fhir.model.utilities.formats.FhirFormat;
import org.hl7.fhir.services.elementmodel.ParserBase;
import org.hl7.fhir.model.utilities.formats.OutputStyle;
import org.hl7.fhir.services.terminology.ValidationResult;
import org.hl7.fhir.utilities.Utilities;
import org.hl7.fhir.utilities.*;
import org.hl7.fhir.utilities.validation.ValidationOptions;
import org.hl7.fhir.validation.instance.utils.DigitalSignatureSupport;
import org.hl7.fhir.validation.instance.utils.DigitalSignatureSupport.SignedInfo;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.OctetKeyPair;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jose.util.X509CertUtils;
import org.hl7.fhir.utilities.filesystem.ManagedFileAccess;

public class PublisherSigner {

  public enum SignatureType { JOSE, DIGSIG };

  // this is the default key, used for testing
  // when the ig is built for release, either on the ci-build or -go-publish, an actual 
  // private key will be used that overrrides this one

  private static final String DEF_X509_CERT = "-----BEGIN CERTIFICATE-----\n"
      + "MIICODCCAd6gAwIBAgIUdHPCVUXJdfWEUg5ZBshVGSnxIl0wCgYIKoZIzj0EAwIw\n"
      + "azELMAkGA1UEBhMCdXMxETAPBgNVBAgMCE1pY2hpZ2FuMQwwCgYDVQQKDANITDcx\n"
      + "EDAOBgNVBAMMB2hsNy5vcmcxEjAQBgNVBAcMCUFubiBBcmJvcjEVMBMGA1UECwwM\n"
      + "SUcgUHVibGlzaGVyMB4XDTI2MTIwOTA2MDAwOFoXDTQ2MTIwOTA2MDAwOFowazEL\n"
      + "MAkGA1UEBhMCdXMxETAPBgNVBAgMCE1pY2hpZ2FuMQwwCgYDVQQKDANITDcxEDAO\n"
      + "BgNVBAMMB2hsNy5vcmcxEjAQBgNVBAcMCUFubiBBcmJvcjEVMBMGA1UECwwMSUcg\n"
      + "UHVibGlzaGVyMFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE4Wih7Vo2fWxrM38F\n"
      + "1BtZYxVOA0/UtD4Y/sEV0eQwAgn5CpJOigakwQShb2qsB0gzhCe/nUawx9hwWHyY\n"
      + "A2/JKKNgMF4wHQYDVR0OBBYEFGIdHlJyrneUGaSoH9KeAfx7/PA1MB8GA1UdIwQY\n"
      + "MBaAFGIdHlJyrneUGaSoH9KeAfx7/PA1MAwGA1UdEwEB/wQCMAAwDgYDVR0PAQH/\n"
      + "BAQDAgbAMAoGCCqGSM49BAMCA0gAMEUCICUO3ed5t4/CBxN6kd6Gil37ett24ar6\n"
      + "OQMEa71W3MxkAiEAjh0nvMn0BjRE+UAwGyjOihsCE+qxBb6jfPJAcD0G2s4=\n"
      + "-----END CERTIFICATE-----";

  private static final String DEF_X509_KEY = "-----BEGIN PRIVATE KEY-----\n"
      + "MIGHAgEAMBMGByqGSM49AgEGCCqGSM49AwEHBG0wawIBAQQgHdTw3reiDp3BwHIJ\n"
      + "ExLXf7tgD4uZ/ONh3F4mq+AzPEShRANCAAThaKHtWjZ9bGszfwXUG1ljFU4DT9S0\n"
      + "Phj+wRXR5DACCfkKkk6KBqTBBKFvaqwHSDOEJ7+dRrDH2HBYfJgDb8ko\n"
      + "-----END PRIVATE KEY-----";


  private IWorkerContext context;

  private X509Certificate certificate;
  private JWK jwk;
  // for an Ed25519 key, which is signed with the JDK's own Ed25519 (Nimbus's needs Google Tink)
  private PrivateKey edPrivateKey;
  // the IG parameter signatures-agent-who: who the signer is said to be (Signature.who, and for the
  // R6 method the signing Provenance's agent.who). Absent or 'true': what can be derived from the
  // certificate; 'false': left as the IG has it; anything else: the agent's who - a reference if it
  // looks like one (Type/id, a URL or a URN), otherwise a display
  @Getter @Setter private String agentWho;
  // the IG parameter signatures-jades: sign as Josh Mandel's JAdES proposal has it (for discussion, not yet in the
  // specification): a JWS in JSON serialization (application/jose+json), detached, with iat (not sigT) and canon in its
  // protected header; the lexical-preserving JSON canonicalization (json-lexical: numbers as they are written); and only
  // Provenances that carry a digital signature left out of what is signed. JOSE signatures, R6 method, JSON only
  @Getter @Setter private boolean jades;

  public static final String CANON_JSON_LEXICAL = "http://hl7.org/fhir/canonicalization/json-lexical";
  private ValidationOptions validationOptions;

  public PublisherSigner(IWorkerContext context, String rootDir, ValidationOptions validationOptions) throws Exception {
    this.context = context;
    this.validationOptions = validationOptions;

    String pem = DEF_X509_CERT;
    String key = DEF_X509_KEY;

    File fc = ManagedFileAccess.file(Utilities.path(rootDir, "input", "signing-key.pem"));
    File fk = ManagedFileAccess.file(Utilities.path(rootDir, "input", "signing-key.key"));
    if (fc.exists() && fk.exists()) {
      pem = FileUtilities.fileToString(fc);
      key = FileUtilities.fileToString(fk);
    } 
    certificate = loadCertificate(pem);
    PrivateKey privateKey = loadPrivateKey(key);
    jwk = createJWK(certificate, privateKey);
    if (privateKey instanceof EdECPrivateKey) {
      edPrivateKey = privateKey;
    }

    System.out.println("Signing Certificate: " + jwk.getKeyType()+" key for Subject: " + certificate.getSubjectDN()+" from: " + certificate.getIssuerDN());
  }

  /**
   * Load X.509 Certificate from PEM string using Nimbus
   */
  public static X509Certificate loadCertificate(String pemCert) throws Exception {
    // Using Nimbus X509CertUtils
    X509Certificate cert = X509CertUtils.parse(pemCert);
    if (cert == null) {
      throw new Exception("Failed to parse certificate - invalid format");
    }
    return cert;
  }

  /**
   * Load Private Key from PEM string
   */
  public static PrivateKey loadPrivateKey(String pemKey) throws Exception {
    // Remove PEM headers and whitespace
    String keyData = pemKey
        .replace("-----BEGIN PRIVATE KEY-----", "")
        .replace("-----END PRIVATE KEY-----", "")
        .replace("-----BEGIN RSA PRIVATE KEY-----", "")
        .replace("-----END RSA PRIVATE KEY-----", "")
        .replaceAll("\\s", "");

    // Decode Base64
    byte[] keyBytes = Base64.decodeBase64(keyData);

    // Create key spec
    PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);

    // Try RSA first, then EC, then Ed25519
    try {
      KeyFactory keyFactory = KeyFactory.getInstance("RSA");
      return keyFactory.generatePrivate(spec);
    } catch (Exception e) {
      try {
        KeyFactory keyFactory = KeyFactory.getInstance("EC");
        return keyFactory.generatePrivate(spec);
      } catch (Exception e2) {
        try {
          KeyFactory keyFactory = KeyFactory.getInstance("Ed25519");
          return keyFactory.generatePrivate(spec);
        } catch (Exception e3) {
          throw new Exception("Unable to load private key as RSA, EC or Ed25519", e3);
        }
      }
    }
  }

  /**
   * Create JWK from X.509 Certificate and Private Key
   */
  public static JWK createJWK(X509Certificate certificate, PrivateKey privateKey) throws Exception {
    if (privateKey instanceof RSAPrivateKey) {
      return createRSAJWK(certificate, (RSAPrivateKey) privateKey);
    } else if (privateKey instanceof ECPrivateKey) {
      return createECJWK(certificate, (ECPrivateKey) privateKey);
    } else if (privateKey instanceof EdECPrivateKey) {
      return createEd25519JWK(certificate);
    } else {
      throw new Exception("Unsupported private key type: " + privateKey.getClass().getName());
    }
  }

  /**
   * Create RSA JWK
   */
  private static RSAKey createRSAJWK(X509Certificate certificate, RSAPrivateKey privateKey) throws Exception {
    RSAPublicKey publicKey = (RSAPublicKey) certificate.getPublicKey();

    return new RSAKey.Builder(publicKey)
        .privateKey(privateKey)
        .x509CertChain(Arrays.asList(com.nimbusds.jose.util.Base64.encode(certificate.getEncoded())))
        .keyID(generateKeyId(certificate))
        .build();
  }

  /**
   * Create EC JWK
   */
  private static ECKey createECJWK(X509Certificate certificate, ECPrivateKey privateKey) throws Exception {
    ECPublicKey publicKey = (ECPublicKey) certificate.getPublicKey();

    // Get the curve from the public key
    Curve curve = Curve.forECParameterSpec(publicKey.getParams());

    return new ECKey.Builder(curve, publicKey)
        .privateKey(privateKey)
        .x509CertChain(Arrays.asList(com.nimbusds.jose.util.Base64.encode(certificate.getEncoded())))
        .keyID(generateKeyId(certificate))
        .build();
  }

  // the DER prefix of an Ed25519 public key's SubjectPublicKeyInfo (RFC 8410); the 32 bytes of the key follow it
  private static final byte[] ED25519_SPKI_PREFIX = { 0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x03, 0x21, 0x00 };

  /**
   * Create an Ed25519 JWK (the public key only: the private key is used with the JDK directly)
   */
  private static OctetKeyPair createEd25519JWK(X509Certificate certificate) throws Exception {
    byte[] spki = certificate.getPublicKey().getEncoded();
    if (spki.length != ED25519_SPKI_PREFIX.length + 32 || !Arrays.equals(Arrays.copyOf(spki, ED25519_SPKI_PREFIX.length), ED25519_SPKI_PREFIX)) {
      throw new Exception("The certificate's public key is not an Ed25519 key");
    }
    return new OctetKeyPair.Builder(Curve.Ed25519, Base64URL.encode(Arrays.copyOfRange(spki, ED25519_SPKI_PREFIX.length, spki.length)))
        .x509CertChain(Arrays.asList(com.nimbusds.jose.util.Base64.encode(certificate.getEncoded())))
        .keyID(generateKeyId(certificate))
        .build();
  }

  /**
   * The JWS algorithm the key signs with: RS256 for RSA; for EC, the one for the key's curve
   * (ES256, ES384, ES512); Ed25519 (RFC 9864) for Ed25519
   */
  private JWSAlgorithm jwsAlgorithm() throws JOSEException {
    switch (jwk.getKeyType().toString()) {
    case "RSA":
      return JWSAlgorithm.RS256;
    case "EC":
      Curve curve = jwk.toECKey().getCurve();
      if (Curve.P_256.equals(curve)) {
        return JWSAlgorithm.ES256;
      } else if (Curve.P_384.equals(curve)) {
        return JWSAlgorithm.ES384;
      } else if (Curve.P_521.equals(curve)) {
        return JWSAlgorithm.ES512;
      }
      throw new IllegalArgumentException("Unsupported EC curve: " + curve);
    case "OKP":
      return new JWSAlgorithm("Ed25519");
    default:
      throw new IllegalArgumentException("Unsupported key type: " + jwk.getKeyType());
    }
  }

  /**
   * Generate a key ID from the certificate
   */
  private static String generateKeyId(X509Certificate certificate) throws Exception {
    // Simple approach: use part of the serial number
    if (certificate.getSerialNumber().toString(16).length() <= 1) {
      return null;
    } else {
      return certificate.getSerialNumber().toString(16);
    }
  }

  /**
   * Alternative method: Create JWK directly from PEM strings
   */
  public static JWK createJWKFromPEM(String pemCert, String pemKey) throws Exception {
    X509Certificate certificate = loadCertificate(pemCert);
    PrivateKey privateKey = loadPrivateKey(pemKey);
    return createJWK(certificate, privateKey);
  }

  /**
   * Utility method to validate the loaded certificate and key match
   */
  public static boolean validateKeyPair(X509Certificate certificate, PrivateKey privateKey) throws Exception {
    // Simple validation: check if the public key from cert matches the private key
    String certPublicKeyAlgorithm = certificate.getPublicKey().getAlgorithm();
    String privateKeyAlgorithm = privateKey.getAlgorithm();

    return certPublicKeyAlgorithm.equals(privateKeyAlgorithm);
  }


  public Instant roundToNearestSecond(Instant instant) {
    // Convert to millis, round to nearest 1000ms, back to Instant
    long epochMillis = instant.toEpochMilli();
    long roundedMillis = Math.round(epochMillis / 1000.0) * 1000;
    return Instant.ofEpochMilli(roundedMillis);
  }

  /**
   * Sign a Bundle the R6 way: sig is the Signature in a Provenance entry whose target is '#/'. What is
   * signed is the Bundle without the entries holding signing Provenances - the whole entry, so that
   * adding a signature doesn't change what the others signed (see https://build.fhir.org/signatures.html)
   *
   * @param signatureProvenances the signing Provenances in the Bundle (ElementModelUtilities.findSignatures)
   */
  public void signBundleR6(Element bnd, List<Element> signatureProvenances, Element sig, SignatureType sigType) throws Exception {
    boolean xml = false;
    String canon = null;
    if (sig.hasChild("targetFormat")) {
      MimeType mt = new MimeType(sig.getNamedChildValue("targetFormat"));
      xml = mt.getBase().contains("xml");
      canon = mt.getParams().get("canonicalization");
    }
    boolean asJades = sigType == SignatureType.JOSE && !xml && (jades || "application/jose+json".equals(sig.getNamedChildValue("sigFormat")));
    List<Element> entriesToIgnore = new ArrayList<>();
    for (Element entry : bnd.getChildrenByName("entry")) {
      Element resource = entry.getNamedChild("resource", false);
      for (Element p : signatureProvenances) {
        // the JAdES proposal leaves out only the Provenances that carry a digital signature (this one does: it is being signed)
        if (p == resource && (!asJades || hasDigitalSignature(p))) {
          entriesToIgnore.add(entry);
        }
      }
    }
    // for discussion (not in the specification): a document's patient notes sections are left out of what is signed,
    // so that the patient can add notes without breaking the signatures - the sections of the Composition itself
    // (not ones inside another section) with the title "Patient's Comments". The validator leaves them out when it
    // checks a signature in a Provenance (BundleValidator.patientNotesSections), so the two have to agree
    entriesToIgnore.addAll(patientNotesSections(bnd));
    if (canon == null) {
      canon = xml ? "http://hl7.org/fhir/canonicalization/xml" : "http://hl7.org/fhir/canonicalization/json";
      if ("document".equals(bnd.getNamedChildValue("type"))) {
        canon += "#document";
      }
    }
    if (asJades && canon.startsWith("http://hl7.org/fhir/canonicalization/json") && !canon.startsWith(CANON_JSON_LEXICAL)) {
      // json -> json-lexical, keeping the variant (#document, #data...)
      canon = CANON_JSON_LEXICAL + canon.substring("http://hl7.org/fhir/canonicalization/json".length());
    }
    Instant instant = roundToNearestSecond(Instant.now());
    if (xml) {
      sig.setChildValue("targetFormat", "application/fhir+xml; canonicalization=\""+canon+"\"");
    } else {
      sig.setChildValue("targetFormat", "application/fhir+json; canonicalization=\""+canon+"\"");
    }
    String when = DateTimeFormatter.ISO_INSTANT.format(instant);
    if (!asJades) {
      // (the JAdES proposal's form is R6's: who and when are the Provenance's)
      sig.setChildValue("when", when);
      setWho(sig);
    }
    Element provenance = null;
    for (Element p : signatureProvenances) {
      if (p.getChildrenByName("signature").contains(sig)) {
        provenance = p;
      }
    }
    if (provenance != null) {
      // the time in the signature (sigT) agrees with the Provenance's own: the signing happens now
      provenance.setChildValue("occurredDateTime", new DateTimeType(when));
    }
    if (provenance != null && !"false".equals(agentWho)) {
      // Signature.who agrees with the Provenance's agent.who: the first agent's, or a new agent's
      Element agent = provenance.hasChild("agent") ? provenance.getChildrenByName("agent").get(0) : provenance.addElement("agent");
      setWho(agent);
    }

    String purpose = null;
    String purposeDesc = null;
    List<Element> types = sig.getChildren("type");
    if (!types.isEmpty()) {
      Element type = types.get(0);
      String system = type.getNamedChildValue("system");
      String code = type.getNamedChildValue("code");
      if (OIDUtilities.isValidOID(code)) {
        purpose = "urn:oid:"+code;
      } else {
        purpose = system+"#"+code;
      }
      purposeDesc = type.getNamedChildValue("display");
      if (purposeDesc == null) {
        ValidationResult vr = context.validateCode(validationOptions, system, null, code, null);
        if (vr.isOk()) {
          purposeDesc = vr.getDisplay();
        }
      }
    }



    ByteArrayOutputStream ba = new ByteArrayOutputStream();
    ParserBase p = Manager.makeParser(context, xml ? FhirFormat.XML : FhirFormat.JSON);

    // an R4/R5 Bundle.signature is part of the document, and is signed: #document leaves out only Bundle.id and Bundle.meta
    if (canon.endsWith("#document")) {
      p.setCanonicalFilter("Bundle.id", "Bundle.meta");
    } else {
      p.setCanonicalFilter();
    }
    p.getElementsToIgnore().clear();
    p.getElementsToIgnore().addAll(entriesToIgnore);
    if (p instanceof org.hl7.fhir.services.elementmodel.JsonParser) {
      ((org.hl7.fhir.services.elementmodel.JsonParser) p).setLexicalNumbers(canon.startsWith(CANON_JSON_LEXICAL));
    }
    p.compose(bnd, ba, OutputStyle.CANONICAL, null);
    byte[] toSign = ba.toByteArray();

    if (asJades) {
      sig.setChildValue("sigFormat", "application/jose+json");
      sig.setChildValue("data", Base64.encodeBase64String(createJades(toSign, canon, instant, purpose, purposeDesc).getBytes(StandardCharsets.US_ASCII)));
    } else if (sigType == SignatureType.JOSE) {
      sig.setChildValue("sigFormat", "application/jose");
      sig.setChildValue("data", Base64.encodeBase64String(removePayload(createJWS(toSign, canon, when, purpose, purposeDesc)).getBytes(StandardCharsets.US_ASCII)));
    } else {
      sig.setChildValue("sigFormat", "application/pkcs7-signature");
      sig.setChildValue("data", Base64.encodeBase64String(generateXMLDetachedSignature(toSign, instant, canon, purpose, purposeDesc)));
    }
  }


  public void signBundleR5(Element bnd, Element sig, SignatureType sigType) throws Exception {
    boolean xml = false;
    String canon = null;
    if (sig.hasChild("targetFormat")) { 
      MimeType mt = new MimeType(sig.getNamedChildValue("targetFormat"));       
      xml = mt.getBase().contains("xml");
      canon = mt.getParams().get("canonicalization");
    }
    if (canon == null) {
      canon = xml ? "http://hl7.org/fhir/canonicalization/xml" : "http://hl7.org/fhir/canonicalization/json";
      if ("document".equals(bnd.getNamedChildValue("type"))) {
        canon += "#document";
      }
    }
    Instant instant = roundToNearestSecond(Instant.now());
    if (xml) {
      sig.setChildValue("targetFormat", "application/fhir+xml; canonicalization=\""+canon+"\"");
    } else {
      sig.setChildValue("targetFormat", "application/fhir+json; canonicalization=\""+canon+"\"");
    }
    String when = DateTimeFormatter.ISO_INSTANT.format(instant);
    sig.setChildValue("when", when);
    setWho(sig);

    String purpose = null;
    String purposeDesc = null;
    List<Element> types = sig.getChildren("type");
    if (!types.isEmpty()) {
      Element type = types.get(0);
      String system = type.getNamedChildValue("system");
      String code = type.getNamedChildValue("code"); 
      if (OIDUtilities.isValidOID(code)) {
        purpose = "urn:oid:"+code;
      } else {
        purpose = system+"#"+code;
      }
      purposeDesc = type.getNamedChildValue("display");
      if (purposeDesc == null) {
        ValidationResult vr = context.validateCode(validationOptions, system, null, code, null);
        if (vr.isOk()) {
          purposeDesc = vr.getDisplay();
        }
      }
    }
    
    

    ByteArrayOutputStream ba = new ByteArrayOutputStream();
    ParserBase p = Manager.makeParser(context, xml ? FhirFormat.XML : FhirFormat.JSON);

    if (canon.endsWith("#document")) {
      p.setCanonicalFilter("Bundle.id", "Bundle.meta", "Bundle.signature");
    } else {
      p.setCanonicalFilter("Bundle.signature");
    }
    p.compose(bnd, ba, OutputStyle.CANONICAL, null);
    byte[] toSign = ba.toByteArray();

    if (sigType == SignatureType.JOSE) {
      sig.setChildValue("sigFormat", "application/jose");
      sig.setChildValue("data", Base64.encodeBase64String(removePayload(createJWS(toSign, canon, when, purpose, purposeDesc)).getBytes(StandardCharsets.US_ASCII)));
    } else {
      sig.setChildValue("sigFormat", "application/pkcs7-signature");
      sig.setChildValue("data", Base64.encodeBase64String(generateXMLDetachedSignature(toSign, instant, canon, purpose, purposeDesc)));
    }
  }

  /**
   * Set an element's who (a Signature's, or a Provenance agent's) as the signatures-agent-who
   * parameter says: from the certificate (absent, or 'true'); not at all ('false'); or the value
   * given - a reference when it looks like one (Type/id, a URL or a URN), otherwise a display
   */
  private void setWho(Element parent) {
    if ("false".equals(agentWho)) {
      return;
    }
    Element who = parent.getNamedChild("who");
    if (who != null) {
      parent.removeChild(who);
    }
    who = parent.addElement("who");
    if (agentWho == null || "true".equals(agentWho)) {
      Element id = who.addElement("identifier");
      id.setChildValue("system", "http://example.org/certificates");
      id.setChildValue("value", certificate.getSubjectX500Principal().getName());
    } else if (agentWho.matches("[A-Z][A-Za-z]+/[A-Za-z0-9\\-\\.]{1,64}") || Utilities.isAbsoluteUrl(agentWho)) {
      who.setChildValue("reference", agentWho);
    } else {
      who.setChildValue("display", agentWho);
    }
  }

  private String removePayload(String jws) {
    String[] parts = jws.split("\\.");
    return parts[0]+".."+parts[2];
  }

  private JWK parseX509c(X509Certificate certificate) throws CertificateException {
    // Extract the public key
    PublicKey publicKey = certificate.getPublicKey();

    // Convert to JWK based on key type
    JWK jwk;
    if (publicKey instanceof RSAPublicKey) {
      jwk = new RSAKey.Builder((RSAPublicKey) publicKey).build();
    } else if (publicKey instanceof ECPublicKey) {
      jwk = new ECKey.Builder(Curve.forECParameterSpec(
          ((ECPublicKey) publicKey).getParams()), (ECPublicKey) publicKey)
          .build();
    } else {
      throw new IllegalArgumentException("Unsupported key type: " + publicKey.getAlgorithm());
    }
    return jwk;
  }

  private static final String PATIENT_NOTES_CODE = "51855-5";
  private static final String PATIENT_NOTES_TITLE = "Patient's Comments";

  /**
   * The patient notes sections (LOINC 51855-5) that are left out of what is signed, in a document Bundle's Composition
   * (its first entry): sections of the Composition itself, with the title "Patient's Comments" (in any case)
   */
  private static List<Element> patientNotesSections(Element bundle) {
    List<Element> res = new ArrayList<>();
    if (!"document".equals(bundle.getNamedChildValue("type"))) {
      return res;
    }
    List<Element> entries = bundle.getChildrenByName("entry");
    Element entry = entries.isEmpty() ? null : entries.get(0);
    Element comp = entry == null ? null : entry.getNamedChild("resource", false);
    if (comp != null && "Composition".equals(comp.fhirType())) {
      findPatientNotes(comp, res);
    }
    return res;
  }

  private static void findPatientNotes(Element parent, List<Element> res) {
    for (Element section : parent.getChildrenByName("section")) {
      boolean notes = false;
      Element code = section.getNamedChild("code");
      if (code != null) {
        for (Element coding : code.getChildrenByName("coding")) {
          notes = notes || ("http://loinc.org".equals(coding.getNamedChildValue("system")) && PATIENT_NOTES_CODE.equals(coding.getNamedChildValue("code")));
        }
      }
      if (notes && PATIENT_NOTES_TITLE.equalsIgnoreCase(section.getNamedChildValue("title"))) { // case doesn't matter
        res.add(section);
      }
    }
  }

  private static boolean hasDigitalSignature(Element provenance) {
    for (Element s : provenance.getChildrenByName("signature")) {
      if (Utilities.existsInList(s.getNamedChildValue("sigFormat"), "application/jose", "application/jose+json", "application/pkcs7-signature", "application/xmldsig+xml")) {
        return true;
      }
    }
    return false;
  }

  /**
   * The JAdES proposal's signature: a flattened JWS in JSON serialization, detached ({ protected, signature }), with alg,
   * kid, x5t#S256, x5c, iat, srCms and canon in its protected header
   */
  public String createJades(byte[] canon, String canonMethod, Instant when, String purpose, String purposeDesc) throws JOSEException, CertificateException {
    JWSHeader.Builder builder = new JWSHeader.Builder(jwsAlgorithm());
    builder.keyID(jwk.getKeyID());
    builder.x509CertSHA256Thumbprint(com.nimbusds.jose.util.X509CertUtils.computeSHA256Thumbprint(certificate));
    List<com.nimbusds.jose.util.Base64> certChain = new ArrayList<>();
    certChain.add(com.nimbusds.jose.util.Base64.encode(certificate.getEncoded()));
    builder.x509CertChain(certChain);
    builder.customParam(DigitalSignatureSupport.JWT_HEADER_IAT, when.getEpochSecond());
    if (purpose != null) {
      builder.customParam(DigitalSignatureSupport.JWT_HEADER_SRCMS, makeSrCMS(purpose, purposeDesc));
    }
    builder.customParam("canon", canonMethod);
    JWSHeader header = builder.build();
    Payload payload = new Payload(Base64URL.encode(canon));
    String compact;
    if (edPrivateKey != null) {
      compact = signEd25519(header, payload);
    } else {
      JWSObject jwsObject = new JWSObject(header, payload);
      JWSSigner signer = "RSA".equals(jwk.getKeyType().toString()) ? new RSASSASigner(jwk.toRSAKey()) : new ECDSASigner(jwk.toECKey());
      jwsObject.sign(signer);
      compact = jwsObject.serialize();
    }
    String[] parts = compact.split("\\.", -1);
    // base64url has no characters that need escaping in JSON
    return "{\"protected\":\"" + parts[0] + "\",\"signature\":\"" + parts[2] + "\"}";
  }

  public String createJWS(byte[] canon, Object canonMethod, String when, String purpose, String purposeDesc) throws JOSEException, ParseException, CertificateException {

    JWSHeader.Builder builder = new JWSHeader.Builder(jwsAlgorithm()).type(JOSEObjectType.JOSE);
    builder.keyID(jwk.getKeyID());
    builder.customParam(DigitalSignatureSupport.JWT_HEADER_SIGT, when).customParam("canon", canonMethod);
    if (purpose != null) {
      builder.customParam(DigitalSignatureSupport.JWT_HEADER_SRCMS, makeSrCMS(purpose, purposeDesc));
    }
 // Add the certificate chain
    try {
        List<com.nimbusds.jose.util.Base64> certChain = new ArrayList<>();
        certChain.add(com.nimbusds.jose.util.Base64.encode(certificate.getEncoded()));
        builder.x509CertChain(certChain);
    } catch (CertificateEncodingException e) {
        throw new RuntimeException("Failed to encode certificate", e);
    }

    JWSHeader header = builder.build();

    // Create payload from bytes
    Payload payload = new Payload(Base64URL.encode(canon));

    if (edPrivateKey != null) {
      return signEd25519(header, payload);
    }

    // Create JWS object
    JWSObject jwsObject = new JWSObject(header, payload);


    // Create signer based on key type
    JWSSigner signer;
    if (jwk.getKeyType().toString().equals("RSA")) {
      signer = new RSASSASigner(jwk.toRSAKey());
    } else if (jwk.getKeyType().toString().equals("EC")) {
      signer = new ECDSASigner(jwk.toECKey());
    } else {
      throw new IllegalArgumentException("Unsupported key type: " + jwk.getKeyType());
    }

    // Sign the JWS
    jwsObject.sign(signer);

    // Return compact serialization
    return jwsObject.serialize();
  }


  /** An Ed25519 JWS, signed with the JDK's Ed25519 */
  private String signEd25519(JWSHeader header, Payload payload) throws JOSEException {
    String signingInput = header.toBase64URL().toString() + "." + payload.toBase64URL().toString();
    try {
      java.security.Signature signer = java.security.Signature.getInstance("Ed25519");
      signer.initSign(edPrivateKey);
      signer.update(signingInput.getBytes(StandardCharsets.US_ASCII));
      return signingInput + "." + Base64URL.encode(signer.sign()).toString();
    } catch (java.security.GeneralSecurityException e) {
      throw new JOSEException(e.getMessage(), e);
    }
  }

  private Object makeSrCMS(String purpose, String purposeDesc) {
    List<Object> list = new ArrayList<Object>();
    Map<String, Object> object = new HashMap<>();
    list.add(object);
    Map<String, Object> commId = new HashMap<>();
    object.put("commId", commId);
    commId.put("id", purpose);
    if (purposeDesc != null) {
      commId.put("desc", purposeDesc);
    }
    return list;
  }

  public byte[] generateXMLDetachedSignature(byte[] signThis, Instant instant, String canon, String purpose, String purposeDesc) throws Exception {
    if (edPrivateKey != null) {
      throw new Exception("XML (pkcs7-signature) signatures with an Ed25519 key are not supported: use a JWS (application/jose) signature, or an RSA or EC key");
    }

    SignedInfo signedInfo = DigitalSignatureSupport.buildSignInfo(certificate, signThis, canon, instant, "signing", purpose, purposeDesc);

    // Sign the SignedInfo with the private key
    PrivateKey privateKey = getPrivateKeyFromJWK(jwk);
    byte[] signatureValue = generateSignatureValue(signedInfo.getSignable(), privateKey);
    String signatureB64 = java.util.Base64.getEncoder().encodeToString(signatureValue);
    String certB64 = java.util.Base64.getEncoder().encodeToString(certificate.getEncoded());

    StringBuilder xml = new StringBuilder();
    xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
    xml.append("<Signature xmlns=\"http://www.w3.org/2000/09/xmldsig#\">\n");
    xml.append(signedInfo.getSource());
    xml.append("  <SignatureValue>").append(signatureB64).append("</SignatureValue>\n");
    xml.append("  <SignedBytes>").append(java.util.Base64.getEncoder().encodeToString(signThis)).append("</SignedBytes>\n");
    xml.append("  <KeyInfo>\n");
    xml.append("    <X509Data>\n");
    xml.append("      <X509Certificate>").append(certB64).append("</X509Certificate>\n");
    xml.append("    </X509Data>\n");
    xml.append("  </KeyInfo>\n");
    if (instant != null) {
      xml.append("  <Object>\n");
      xml.append("    <x:QualifyingProperties xmlns:x=\"http://uri.etsi.org/01903/v1.3.2#\" Target=\"#signature\">\n");
      // no whitespace in the XADES signed block
      xml.append("      <x:SignedProperties Id=\"SignedProperties\"><x:SignedSignatureProperties><x:SigningTime>"+DateTimeFormatter.ISO_INSTANT.format(instant)+
          "</x:SigningTime></x:SignedSignatureProperties>"+DigitalSignatureSupport.cmmId(purpose, purposeDesc)+"</x:SignedProperties>\n");
      xml.append("    </x:QualifyingProperties>");
      xml.append("  </Object>\n");
    }
    xml.append("</Signature>\n");
    
    return xml.toString().getBytes(StandardCharsets.US_ASCII);
  }

  // Helper method to generate signature value
  private static byte[] generateSignatureValue(byte[] data, PrivateKey privateKey) throws Exception {
    String signatureAlgorithm = privateKey.getAlgorithm().equals("RSA") ? 
        "SHA256withRSA" : "SHA256withECDSA";

    java.security.Signature signature = java.security.Signature.getInstance(signatureAlgorithm);
    signature.initSign(privateKey);
    signature.update(data);
    return signature.sign();
  }

  private static PrivateKey getPrivateKeyFromJWK(JWK jwk) throws Exception {
    if (jwk.getKeyType().toString().equals("RSA")) {
      return jwk.toRSAKey().toPrivateKey();
    } else if (jwk.getKeyType().toString().equals("EC")) {
      return jwk.toECKey().toPrivateKey();
    } else {
      throw new Exception("Unsupported key type: " + jwk.getKeyType());
    }
  }

}
