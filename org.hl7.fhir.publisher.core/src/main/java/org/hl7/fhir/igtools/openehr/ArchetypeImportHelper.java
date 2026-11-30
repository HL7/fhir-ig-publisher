package org.hl7.fhir.igtools.openehr;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;
import org.hl7.fhir.model.core.DataType;
import org.hl7.fhir.model.core.DateTimeType;
import org.hl7.fhir.model.core.DateType;
import org.hl7.fhir.model.core.Duration;
import org.hl7.fhir.model.core.ElementDefinition.ConstraintSeverity;
import org.hl7.fhir.model.core.ElementDefinition.ElementDefinitionConstraintComponent;

import ca.uhn.fhir.model.api.TemporalPrecisionEnum;

public class ArchetypeImportHelper {

  public static ElementDefinitionConstraintComponent createDateConstraint(String name, String id, String sn, String patternConstraint) {
    ElementDefinitionConstraintComponent constraint = new ElementDefinitionConstraintComponent();
    constraint.setKey(name+"-"+id+"-"+sn+"-date-pattern");
    constraint.setSeverity(ConstraintSeverity.ERROR);
    constraint.setHuman("Date must be in "+patternConstraint+" format");
    String regex = patternConstraint.replace("YYYY", "\\d{4}")
                                    .replace("MM", "(0[1-9]|1[0-2]|[1-9])")
                                    .replace("DD", "(0[1-9]|[12][0-9]|3[01]|[1-9])");
    constraint.setExpression("matches('^" + regex + "$')");
    return constraint;
  }

  public static ElementDefinitionConstraintComponent createDateTimeConstraint(String name, String id, String sn,
      String patternConstraint) {
    ElementDefinitionConstraintComponent constraint = new ElementDefinitionConstraintComponent();
    constraint.setKey(name+"-"+id+"-"+sn+"-datetime-pattern");
    constraint.setSeverity(ConstraintSeverity.ERROR);
    constraint.setHuman("DateTime must be in "+patternConstraint+" format");
    String regex = patternConstraint.replace("YYYY", "\\d{4}")
                                    .replace("MM", "(0[1-9]|1[0-2])")
                                    .replace("DD", "(0[1-9]|[12][0-9]|3[01])")
                                    .replace("hh", "([01][0-9]|2[0-3])")
                                    .replace("mm", "([0-5][0-9])")
                                    .replace("ss", "([0-5][0-9])");
    constraint.setExpression("matches('^"+regex+"$')");
    return constraint;
  }

  public static DataType dateFromString(String iso8601Date) {
    if (iso8601Date == null || iso8601Date.isEmpty()) {
      throw new IllegalArgumentException("Date string cannot be null or empty");
    }

    Pattern pattern = Pattern.compile("(\\d{4})-?(0[1-9]|1[0-2])?-?(0[1-9]|[12][0-9]|3[01])?");

    Matcher matcher = pattern.matcher(iso8601Date);
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Invalid ISO 8601 duration format: " + iso8601Date);
    }

    // Extract components
    String years = null;
    String months = null;
    String days = null;
    if(matcher.groupCount()>0) {
      years = matcher.group(1);
    }
    if(matcher.groupCount()>1) {
      months = matcher.group(2);
    }
    if(matcher.groupCount()>2) {
      days = matcher.group(3);
    }

    DateType date = new DateType();
    date.setPrecision(TemporalPrecisionEnum.DAY);
    if (StringUtils.isNotEmpty(days)) {
      date.setDay(Integer.parseInt(days));
    }else {
      date.setPrecision(TemporalPrecisionEnum.MONTH);
    }
    if (StringUtils.isNotEmpty(months)) {
      date.setMonth(Integer.parseInt(months));
    }else {
      date.setPrecision(TemporalPrecisionEnum.YEAR);
    }
    if (StringUtils.isNotEmpty(years)) {
      date.setYear(Integer.parseInt(years));
    }

    return date;
  }

  public static DataType dateTimeFromString(String iso8601Duration) {
    if (iso8601Duration == null || iso8601Duration.isEmpty()) {
      throw new IllegalArgumentException("Duration string cannot be null or empty");
    }

    Pattern pattern = Pattern.compile("(\\d{4})-?(0[1-9]|1[0-2])?-?(0[1-9]|[12]\\d|3[01])?T?([01]\\d|2[0-3])?:?([0-5]\\d)?:?([0-5]\\d)?");

    Matcher matcher = pattern.matcher(iso8601Duration);
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Invalid ISO 8601 duration format: " + iso8601Duration);
    }

    // Extract components
    String years = null;
    String months = null;
    String days = null;
    String hours = null;
    String minutes = null;
    String seconds = null;
    if(matcher.groupCount()>0) {
      years = matcher.group(1);
    }
    if(matcher.groupCount()>1) {
      months = matcher.group(2);
    }
    if(matcher.groupCount()>2) {
      days = matcher.group(3);
    }
    if(matcher.groupCount()>3) {
      hours = matcher.group(4);
    }
    if(matcher.groupCount()>4) {
      minutes = matcher.group(5);
    }
    if(matcher.groupCount()>5) {
      seconds = matcher.group(6);
    }

    // Find the most significant (first non-zero) component and return as Quantity
    DateTimeType dateTime = new DateTimeType();
    dateTime.setPrecision(TemporalPrecisionEnum.SECOND); // Default to second precision
    if (StringUtils.isNotEmpty(seconds)) {
      dateTime.setSecond(Integer.parseInt(seconds));
    }else {
      dateTime.setPrecision(TemporalPrecisionEnum.MINUTE);
    }
    if (StringUtils.isNotEmpty(minutes)) {
      dateTime.setMinute(Integer.parseInt(minutes));
    }else {
      // Note: The order of setting precision is important. We set the precision to the most significant component first. TemporalPrecisionEnum.HOUR is missing!!
      dateTime.setPrecision(TemporalPrecisionEnum.MINUTE);
    }
    if (StringUtils.isNotEmpty(hours)) {
      dateTime.setHour(Integer.parseInt(hours));
    }else {
      dateTime.setPrecision(TemporalPrecisionEnum.DAY);
    }
    if (StringUtils.isNotEmpty(days)) {
      dateTime.setDay(Integer.parseInt(days));
    }else {
      dateTime.setPrecision(TemporalPrecisionEnum.MONTH);
    }
    if (StringUtils.isNotEmpty(months)) {
      dateTime.setMonth(Integer.parseInt(months));
    }else {
      dateTime.setPrecision(TemporalPrecisionEnum.YEAR);
    }
    if (StringUtils.isNotEmpty(years)) {
      dateTime.setYear(Integer.parseInt(years));
    }

    return dateTime;
  }

  public static DataType durationFromPeriod(String iso8601Duration) {
    if (iso8601Duration == null || iso8601Duration.isEmpty()) {
      throw new IllegalArgumentException("Duration string cannot be null or empty");
    }

    // Pattern to parse ISO 8601 duration
    Pattern pattern = Pattern.compile("P(?:(\\d+)Y)?(?:(\\d+)M)?(?:(\\d+)W)?(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+(?:\\.\\d+)?)S)?)?");

    Matcher matcher = pattern.matcher(iso8601Duration);
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Invalid ISO 8601 duration format: " + iso8601Duration);
    }

    // Extract components
    String years = matcher.group(1);
    String months = matcher.group(2);
    String weeks = matcher.group(3);
    String days = matcher.group(4);
    String hours = matcher.group(5);
    String minutes = matcher.group(6);
    String seconds = matcher.group(7);

    // Find the most significant (first non-zero) component and return as Quantity
    if (years != null) {
      return new Duration().setValue(Long.parseLong(years)).setUnit("a").setSystem("http://unitsofmeasure.org").setCode("a");
    }
    if (months != null) {
      return new Duration().setValue(Long.parseLong(months)).setUnit("mo").setSystem("http://unitsofmeasure.org").setCode("mo");
    }
    if (weeks != null) {
      return new Duration().setValue(Long.parseLong(weeks)).setUnit("wk").setSystem("http://unitsofmeasure.org").setCode("wk");
    }
    if (days != null) {
      return new Duration().setValue(Long.parseLong(days)).setUnit("d").setSystem("http://unitsofmeasure.org").setCode("d");
    }
    if (hours != null) {
      return new Duration().setValue(Long.parseLong(hours)).setUnit("h").setSystem("http://unitsofmeasure.org").setCode("h");
    }
    if (minutes != null) {
      return new Duration().setValue(Long.parseLong(minutes)).setUnit("min").setSystem("http://unitsofmeasure.org").setCode("min");
    }
    if (seconds != null) {
      return new Duration().setValue(Double.parseDouble(seconds)).setUnit("s").setSystem("http://unitsofmeasure.org").setCode("s");
    }

    // Default to 0 seconds
    return new Duration().setValue(0).setUnit("s").setSystem("http://unitsofmeasure.org").setCode("s");
  }
}
