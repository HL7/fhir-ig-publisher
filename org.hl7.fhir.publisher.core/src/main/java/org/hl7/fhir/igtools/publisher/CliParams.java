package org.hl7.fhir.igtools.publisher;

import java.util.ArrayList;
import java.util.List;

public class CliParams {

	public static final String DEBUG_LOG = "-debug-log";
	public static final String TRACE_LOG = "-trace-log";

	public static final String SSRF_PROTECTION_ENABLED_PARAM = "-ssrf-protection-enabled";

	public static final String THREADS = "-threads";
	public static final String THREADED = "-threaded";
	public static final int OPTIMAL_THREADS = 10;

	public static String getNamedParam(String[] args, String param) {
	  boolean found = false;
	  for (String a : args) {
		if (found)
		  return a;
		if (a.equals(param)) {
		  found = true;
		}
	  }
	  return null;
	}

	/**
	 * Returns every value supplied after a repeated flag, in command-line order.
	 * Use for flags that may be specified more than once, e.g. {@code -po a.po -po b.po}.
	 * A trailing occurrence of the flag with no following value is ignored.
	 */
	public static List<String> getNamedParams(String[] args, String param) {
	  List<String> values = new ArrayList<>();
	  for (int i = 0; i < args.length - 1; i++) {
		if (args[i].equals(param)) {
		  values.add(args[i + 1]);
		}
	  }
	  return values;
	}

	/** what "*" in fhir-settings.json comes to, on a machine with at least that many cores: more threads than this gain very little */
	public static final int OPTIMAL_THREADS = 10;

	/**
	 * How many threads the publisher may use for work that it can do in parallel. -threads {n} is the user's
	 * number, whatever the machine has; -threaded leaves it to the publisher, which uses one thread per core.
	 * If neither is on the command line, the "threads" setting in fhir-settings.json applies: a number, which
	 * is used as it is, or "*", for which the publisher uses {@link #OPTIMAL_THREADS} threads, or one per core
	 * if the machine has fewer cores than that.
	 *
	 * @param cores the number of cores (Runtime.availableProcessors())
	 * @param setting the "threads" setting from fhir-settings.json; null if there isn't one
	 * @return the number of threads; 0 if nothing asks for any
	 * @throws IllegalArgumentException if -threads or the setting isn't a whole number of 0 or more (or, for the setting, "*")
	 */
	public static int getThreads(String[] args, int cores, String setting) {
	  if (hasNamedParam(args, THREADS)) {
		return parseThreads(getNamedParam(args, THREADS), THREADS);
	  }
	  if (hasNamedParam(args, THREADED)) {
        return Math.min(OPTIMAL_THREADS, cores);
	  }
	  if (setting == null) {
		return 0;
	  }
	  if ("*".equals(setting.trim())) {
		return Math.min(OPTIMAL_THREADS, cores);
	  }
	  return parseThreads(setting, "\"threads\" in fhir-settings.json");
	}

	private static int parseThreads(String value, String source) {
	  try {
		int threads = Integer.parseInt(value == null ? "" : value.trim());
		if (threads >= 0) {
		  return threads;
		}
	  } catch (NumberFormatException e) {
		// reported below
	  }
	  throw new IllegalArgumentException(source+" needs a whole number of 0 or more"+(THREADS.equals(source) ? "" : " or \"*\"")+", not '"+value+"'");
	}

	public static boolean hasNamedParam(String[] args, String param) {
	  for (String a : args) {
		if (a.equals(param)) {
		  return true;
		}
	  }
	  return false;
	}
}
