package org.hl7.fhir.igtools.openehr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import javax.xml.parsers.ParserConfigurationException;

import org.hl7.fhir.model.core.DataType;
import org.hl7.fhir.model.core.DateTimeType;
import org.hl7.fhir.model.core.DateType;
import org.hl7.fhir.model.core.ElementDefinition.ElementDefinitionConstraintComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

import ca.uhn.fhir.model.api.TemporalPrecisionEnum;

class ArchetypeImportHelperTest {

  private String testIsu8601DateTime1;
  private String testIsu8601DateTime2;
  private String testIsu8601DateTime3;

  @BeforeEach
  void setUp() {
    testIsu8601DateTime1 = "PT0S";
    testIsu8601DateTime2 = "PT24H";
    testIsu8601DateTime3 = "P3M";
  }

  @Test
  void testCreateDateConstraintYearMonthDay() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateConstraint("test", "id1", null,
        "YYYY-MM-DD");
    assertNotNull(ref);
    assertEquals("matches('^\\d{4}-(0[1-9]|1[0-2]|[1-9])-(0[1-9]|[12][0-9]|3[01]|[1-9])$')", ref.getExpression());
  }

  @Test
  void testCreateDateConstraintYearMonth() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateConstraint("test", "id1", null,
        "YYYY-MM");
    assertNotNull(ref);
    assertEquals("matches('^\\d{4}-(0[1-9]|1[0-2]|[1-9])$')", ref.getExpression());
  }

  @Test
  void testCreateDateConstraintYear() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateConstraint("test", "id1", null, "YYYY");
    assertNotNull(ref);
    assertEquals("matches('^\\d{4}$')", ref.getExpression());
  }

  @Test
  void testCreateDateTimeConstraintYearMonthDayHourMinuteSecond() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateTimeConstraint("test", "id1", null,
        "YYYY-MM-DDThh:mm:ss");
    assertNotNull(ref);
    assertEquals(
        "matches('^\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])T([01][0-9]|2[0-3]):([0-5][0-9]):([0-5][0-9])$')",
        ref.getExpression());
  }

  @Test
  void testCreateDateTimeConstraintYearMonthDayHourMinute() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateTimeConstraint("test", "id1", null,
        "YYYY-MM-DDThh:mm");
    assertNotNull(ref);
    assertEquals("matches('^\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])T([01][0-9]|2[0-3]):([0-5][0-9])$')",
        ref.getExpression());
  }

  @Test
  void testCreateDateTimeConstraintYearMonthDayHour() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateTimeConstraint("test", "id1", null,
        "YYYY-MM-DDThh");
    assertNotNull(ref);
    assertEquals("matches('^\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])T([01][0-9]|2[0-3])$')",
        ref.getExpression());
  }

  @Test
  void testDateFromStringYearMonthDay() {
    DataType ref = ArchetypeImportHelper.dateFromString("2023-06-15");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateTimeType = (DateType) ref;
    assertEquals(TemporalPrecisionEnum.DAY, dateTimeType.getPrecision());
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth());
    assertEquals(15, dateTimeType.getDay());
  }
  
  @Test
  void testDateFromStringYearMonth() {
    DataType ref = ArchetypeImportHelper.dateFromString("2023-06");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateTimeType = (DateType) ref;
    assertEquals(TemporalPrecisionEnum.MONTH, dateTimeType.getPrecision());
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth());
  }
  
  @Test
  void testDateFromStringYear() {
    DataType ref = ArchetypeImportHelper.dateFromString("2023");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateTimeType = (DateType) ref;
    assertEquals(TemporalPrecisionEnum.YEAR, dateTimeType.getPrecision());
    assertEquals(2023, dateTimeType.getYear());
  }

  @Test
  void testDateTimeFromStringYearMonthDayHourMinuteSecond() {
    DataType ref = ArchetypeImportHelper.dateTimeFromString("2023-06-15T12:30:00");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth());
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
    assertEquals(30, dateTimeType.getMinute());
    assertEquals(0, dateTimeType.getSecond());
  }
  
  @Test
  void testDateTimeFromStringYearMonthDayHourMinute() {
    DataType ref = ArchetypeImportHelper.dateTimeFromString("2023-06-15T12:30");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth());
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
    assertEquals(30, dateTimeType.getMinute());
  }
  
  @Test
  void testDateTimeFromStringYearMonthDayHour() {
    DataType ref = ArchetypeImportHelper.dateTimeFromString("2023-06-15T12");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    dateTimeType.getPrecision();
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth());
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
  }
  
  @Test
  void testDateTimeFromStringYearMonthDay() {
    DataType ref = ArchetypeImportHelper.dateTimeFromString("2023-06-15");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.DAY, dateTimeType.getPrecision());
    dateTimeType.getPrecision();
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth());
    assertEquals(15, dateTimeType.getDay());
  }
  
  @Test
  void testDateTimeFromStringYearMonth() {
    DataType ref = ArchetypeImportHelper.dateTimeFromString("2023-06");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MONTH, dateTimeType.getPrecision());
    dateTimeType.getPrecision();
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth());
  }
  
  @Test
  void testDateTimeFromStringYear() {
    DataType ref = ArchetypeImportHelper.dateTimeFromString("2023");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.YEAR, dateTimeType.getPrecision());
    dateTimeType.getPrecision();
    assertEquals(2023, dateTimeType.getYear());
  }

  @Test
  void testDurationFromPeriod1() throws ParserConfigurationException, SAXException, IOException {
    DataType ref = ArchetypeImportHelper.durationFromPeriod(testIsu8601DateTime1);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.Duration);
  }

  @Test
  void testDurationFromPeriod2() throws ParserConfigurationException, SAXException, IOException {

    DataType ref = ArchetypeImportHelper.durationFromPeriod(testIsu8601DateTime2);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.Duration);
  }

  @Test
  void testDurationFromPeriod3() throws ParserConfigurationException, SAXException, IOException {
    DataType ref = ArchetypeImportHelper.durationFromPeriod(testIsu8601DateTime3);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.Duration);
  }

}
