package org.hl7.fhir.igtools.openehr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import javax.xml.parsers.ParserConfigurationException;

import org.hl7.fhir.model.core.DataType;
import org.hl7.fhir.model.core.DateTimeType;
import org.hl7.fhir.model.core.DateType;
import org.hl7.fhir.model.core.ElementDefinition.ElementDefinitionConstraintComponent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer;
import org.xml.sax.SAXException;

import ca.uhn.fhir.model.api.TemporalPrecisionEnum;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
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
  
  // Test cases for createDateConstraint methods
  @Test
  @Order(1)
  void testCreateDateConstraintYearMonthDay() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateConstraint("test", "id1", null,
        "YYYY-MM-DD");
    assertNotNull(ref);
    assertEquals("toString().matches('^\\\\d{4}-(0[1-9]|1[0-2]|[1-9])-(0[1-9]|[12][0-9]|3[01]|[1-9])$')", ref.getExpression());
  }

  @Test
  @Order(2)
  void testCreateDateConstraintYearMonth() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateConstraint("test", "id1", null,
        "YYYY-MM");
    assertNotNull(ref);
    assertEquals("toString().matches('^\\\\d{4}-(0[1-9]|1[0-2]|[1-9])$')", ref.getExpression());
  }

  @Test
  @Order(3)
  void testCreateDateConstraintYear() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateConstraint("test", "id1", null, "YYYY");
    assertNotNull(ref);
    assertEquals("toString().matches('^\\\\d{4}$')", ref.getExpression());
  }
  
  //Test cases for createDateTimeConstraint methods
  @Test
  @Order(4)
  void testCreateDateTimeConstraintYearMonthDayHourMinuteSecond() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateTimeConstraint("test", "id1", null,
        "YYYY-MM-DDThh:mm:ss");
    assertNotNull(ref);
    assertEquals(
        "toString().matches('^\\\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])T([01][0-9]|2[0-3]):([0-5][0-9]):([0-5][0-9])$')",
        ref.getExpression());
  }

  @Test
  @Order(5)
  void testCreateDateTimeConstraintYearMonthDayHourMinute() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateTimeConstraint("test", "id1", null,
        "YYYY-MM-DDThh:mm");
    assertNotNull(ref);
    assertEquals("toString().matches('^\\\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])T([01][0-9]|2[0-3]):([0-5][0-9])$')",
        ref.getExpression());
  }

  @Test
  @Order(6)
  void testCreateDateTimeConstraintYearMonthDayHour() {
    ElementDefinitionConstraintComponent ref = ArchetypeImportHelper.createDateTimeConstraint("test", "id1", null,
        "YYYY-MM-DDThh");
    assertNotNull(ref);
    assertEquals("toString().matches('^\\\\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])T([01][0-9]|2[0-3])$')",
        ref.getExpression());
  }

  // Test cases for dateFromString methods
  @Test
  @Order(7)
  void testDateFromStringYearMonthDay1() {
    String testDate = "2023-06-15";
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(testDate, dateType.getValueAsString());
    assertEquals(TemporalPrecisionEnum.DAY, dateType.getPrecision());
    assertEquals(2023, dateType.getYear());
    assertEquals(6, dateType.getMonth()+1);
    assertEquals(15, dateType.getDay());
  }
  
  @Test
  @Order(8)
  void testDateFromStringYearMonthDay2() {
    String testDate = "2023-12-31";
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(testDate, dateType.getValueAsString());
    assertEquals(TemporalPrecisionEnum.DAY, dateType.getPrecision());
    assertEquals(2023, dateType.getYear());
    assertEquals(12, dateType.getMonth()+1);
    assertEquals(31, dateType.getDay());
  }
  
  @Test
  @Order(9)
  void testDateFromStringYearMonthDay3() {
    String testDate = "2023-01-01";
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(testDate, dateType.getValueAsString());
    assertEquals(TemporalPrecisionEnum.DAY, dateType.getPrecision());
    assertEquals(2023, dateType.getYear());
    assertEquals(1, dateType.getMonth()+1);
    assertEquals(1, dateType.getDay());
  }
  
  @Test
  @Order(10)
  void testDateFromStringYearMonthQuestmarkDay() {
    String testDate = "2023-06-??";
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(TemporalPrecisionEnum.DAY, dateType.getPrecision());
    assertTrue(dateType.getValueAsString().startsWith("2023-06"));
    assertEquals(2023, dateType.getYear());
    assertEquals(6, dateType.getMonth()+1);
    assertEquals(1, dateType.getDay());
  }
  
  @Test
  @Order(11)
  void testDateFromStringYearQuestmarkMonthDay() {
    String testDate = "2023-??-??";
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(TemporalPrecisionEnum.DAY, dateType.getPrecision());
    assertTrue(dateType.getValueAsString().startsWith("2023"));
    assertEquals(2023, dateType.getYear());
    assertEquals(1, dateType.getMonth()+1);
    assertEquals(1, dateType.getDay());
  }
  
  @Test
  @Order(12)
  void testDateFromStringYearMonthXesDay() {
    String testDate = "2023-06-XX";
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(TemporalPrecisionEnum.MONTH, dateType.getPrecision());
    assertTrue(dateType.getValueAsString().startsWith("2023-06"));
    assertEquals(2023, dateType.getYear());
    assertEquals(6, dateType.getMonth()+1);
  }
  
  @Test
  @Order(13)
  void testDateFromStringYearMonth1() {
    String testDate = "2023-01";    
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(testDate, dateType.getValueAsString());
    assertEquals(TemporalPrecisionEnum.MONTH, dateType.getPrecision());
    assertEquals(2023, dateType.getYear());
    assertEquals(1, dateType.getMonth()+1);
  }
  
  @Test
  @Order(14)
  void testDateFromStringYearMonth2() {
    String testDate = "2023-06";    
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(testDate, dateType.getValueAsString());
    assertEquals(TemporalPrecisionEnum.MONTH, dateType.getPrecision());
    assertEquals(2023, dateType.getYear());
    assertEquals(6, dateType.getMonth()+1);
  }
  
  @Test
  @Order(15)
  void testDateFromStringYearMonth3() {
    String testDate = "2023-12";    
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(testDate, dateType.getValueAsString());
    assertEquals(TemporalPrecisionEnum.MONTH, dateType.getPrecision());
    assertEquals(2023, dateType.getYear());
    assertEquals(12, dateType.getMonth()+1);
  }
  
  @Test
  @Order(16)
  void testDateFromStringYearQuestmarkMonth() {
    String testDate = "2023-??";    
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(TemporalPrecisionEnum.MONTH, dateType.getPrecision());
    assertTrue(dateType.getValueAsString().startsWith("2023"));
    assertEquals(2023, dateType.getYear());
  }
  
  @Test
  @Order(17)
  void testDateFromStringYearMonthXes() {
    String testDate = "2023-XX";    
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals("2023", dateType.getValueAsString());
    assertEquals(TemporalPrecisionEnum.YEAR, dateType.getPrecision());
    assertEquals(2023, dateType.getYear());
  }
  
  @Test
  @Order(18)
  void testDateFromStringYear() {
    String testDate = "2023";
    DataType ref = ArchetypeImportHelper.dateFromString(testDate);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateType);
    DateType dateType = (DateType) ref;
    assertEquals(testDate, dateType.getValueAsString());
    assertEquals(TemporalPrecisionEnum.YEAR, dateType.getPrecision());
    assertEquals(2023, dateType.getYear());
  }
  
  // Test cases for dateTimeFromString methods
  @Test
  @Order(19)
  void testDateTimeFromStringYearMonthDayHourMinuteSecond() {
    String testDateTime = "2023-06-15T12:30:00";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertTrue(dateTimeType.getValueAsString().startsWith(testDateTime));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
    assertEquals(30, dateTimeType.getMinute());
    assertEquals(0, dateTimeType.getSecond());
  }
  
  @Test
  @Order(20)
  void testDateTimeFromStringYearMonthDayHourMinuteQuestmarkSecond() {
    String testDateTime = "2023-06-15T12:30:??";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.SECOND, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith("2023-06-15T12:30"));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
    assertEquals(30, dateTimeType.getMinute());
    assertEquals(0, dateTimeType.getSecond());
  }
  
  @Test
  @Order(21)
  void testDateTimeFromStringYearMonthDayHourMinuteXesSecond() {
    String testDateTime = "2023-06-15T12:30:XX";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith("2023-06-15T12:30"));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
    assertEquals(30, dateTimeType.getMinute());
  }
  
  @Test
  @Order(22)
  void testDateTimeFromStringYearMonthDayHourMinute() {
    DataType ref = ArchetypeImportHelper.dateTimeFromString("2023-06-15T12:30");
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
    assertEquals(30, dateTimeType.getMinute());
  }
  
  @Test
  @Order(23)
  void testDateTimeFromStringYearMonthDayHourQuestmarkMinute() {
    String testDateTime = "2023-06-15T12:??";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith("2023-06-15T12"));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
  }
  
  @Test
  @Order(24)
  void testDateTimeFromStringYearMonthDayHourQuestmarkMinuteXesSecond() {
    String testDateTime = "2023-06-15T12:??:XX";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith("2023-06-15T12"));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
  }
  
  @Test
  @Order(25)
  void testDateTimeFromStringYearMonthDayHourQuestmarkMinuteSecond() {
    String testDateTime = "2023-06-15T12:??:??";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.SECOND, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith("2023-06-15T12"));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
    assertEquals(0, dateTimeType.getMinute());
    assertEquals(0, dateTimeType.getSecond());
  }
  
  @Test
  @Order(26)
  void testDateTimeFromStringYearMonthDayHourXesMinuteSecond() {
    String testDateTime = "2023-06-15T12:XX:XX";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith("2023-06-15T12"));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
    assertEquals(0, dateTimeType.getMinute());
    assertEquals(0, dateTimeType.getSecond());
  }
  
  @Test
  @Order(27)
  void testDateTimeFromStringYearMonthDayHour() {
    String testDateTime = "2023-06-15T12";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith(testDateTime));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
    assertEquals(12, dateTimeType.getHour());
  }
  
  @Test
  @Order(28)
  void testDateTimeFromStringYearMonthDayQuestmarkHour() {
    String testDateTime = "2023-06-15T??";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith("2023-06-15T"));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
  }
  
  @Test
  @Order(29)
  void testDateTimeFromStringYearMonthDayQuestmarkHourMinute() {
    String testDateTime = "2023-06-15T??:??";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MINUTE, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith("2023-06-15T"));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
  }
  
  @Test
  @Order(30)
  void testDateTimeFromStringYearMonthDayQuestmarkHourMinuteSecond() {
    String testDateTime = "2023-06-15T??:??:??";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.SECOND, dateTimeType.getPrecision());
    assertTrue(dateTimeType.getValueAsString().startsWith("2023-06-15T"));
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
  }
  
  @Test
  @Order(31)
  void testDateTimeFromStringYearMonthDayXeskHourMinuteSecond() {
    String testDateTime = "2023-06-15TXX:XX:XX";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.DAY, dateTimeType.getPrecision());
    assertEquals("2023-06-15", dateTimeType.getValueAsString());
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
  }
  
  @Test
  @Order(32)
  void testDateTimeFromStringYearMonthDay() {
    String testDateTime = "2023-06-15";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.DAY, dateTimeType.getPrecision());
    assertEquals(testDateTime, dateTimeType.getValueAsString());
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
    assertEquals(15, dateTimeType.getDay());
  }
  
  @Test
  @Order(33)
  void testDateTimeFromStringYearMonth() {
    String testDateTime = "2023-06";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.MONTH, dateTimeType.getPrecision());
    assertEquals(testDateTime, dateTimeType.getValueAsString());
    assertEquals(2023, dateTimeType.getYear());
    assertEquals(6, dateTimeType.getMonth()+1);
  }
  
  @Test
  @Order(34)
  void testDateTimeFromStringYear() {
    String testDateTime = "2023";
    DataType ref = ArchetypeImportHelper.dateTimeFromString(testDateTime);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.DateTimeType);
    DateTimeType dateTimeType = (DateTimeType) ref;
    assertEquals(TemporalPrecisionEnum.YEAR, dateTimeType.getPrecision());
    assertEquals(testDateTime, dateTimeType.getValueAsString());
    assertEquals(2023, dateTimeType.getYear());
  }

  @Test
  @Order(35)
  void testDurationFromPeriod1() throws ParserConfigurationException, SAXException, IOException {
    DataType ref = ArchetypeImportHelper.durationFromPeriod(testIsu8601DateTime1);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.Duration);
  }

  @Test
  @Order(36)
  void testDurationFromPeriod2() throws ParserConfigurationException, SAXException, IOException {

    DataType ref = ArchetypeImportHelper.durationFromPeriod(testIsu8601DateTime2);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.Duration);
  }

  @Test
  @Order(37)
  void testDurationFromPeriod3() throws ParserConfigurationException, SAXException, IOException {
    DataType ref = ArchetypeImportHelper.durationFromPeriod(testIsu8601DateTime3);
    assertNotNull(ref);
    assertTrue(ref instanceof org.hl7.fhir.model.core.Duration);
  }

}
