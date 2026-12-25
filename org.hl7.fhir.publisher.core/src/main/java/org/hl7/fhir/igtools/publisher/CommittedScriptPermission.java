package org.hl7.fhir.igtools.publisher;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.hl7.fhir.exceptions.FHIRException;

/**
 * Scripts and programs committed to the IG's repository. IG editors are used to running the scripts in an IG's root
 * folder (_genonce, _updatePublisher...), and to running the jars and programs that sit beside them, and they arrive with
 * every pull, so anyone who can get a change into the repository can run code on the computer of everyone who builds
 * the IG. As an editorial practice, IGs don't contain scripts or programs: people who want them get them from their
 * source, and keep them out of the IG's repository.
 *
 * A script is a file with a script extension (see SCRIPT_EXTENSIONS) or whose first line starts with '#!'. A program is
 * a file with a program extension (see PROGRAM_EXTENSIONS), or whose content is one, whatever it is called: a native
 * executable or library (ELF, Mach-O, Windows PE), a Java class, or a jar (a zip with classes or a manifest in it - other
 * zips are fine). Only files git tracks count, so ones the user put in the IG's folder and git ignores are fine . When the
 * folder isn't a git repository, or git can't be run, only the files in the root folder are checked: nothing arrives
 * with a pull then, so the sub-folders don't matter, but people still run what is in the root folder out of habit. The
 * executable bit doesn't count: plenty of IGs have it on content files.
 *
 * Scripts and programs in the root folder stop the ci-build: it refuses to build the IG. Locally, for now, they are an
 * error in qa.html (a warning once the user has accepted them). In a future version the local build will stop too,
 * unless the user has accepted them for the IG: with -allow-committed-scripts, which records the IG's folder (where it
 * really is) in "allowCommittedScripts" in fhir-settings.json (that already works, so people can accept them now).
 * Accepting them doesn't apply to the ci-build. What they do is not checked: accepting them is the user's decision.
 * Ones in sub-folders are a warning, everywhere
 */
public class CommittedScriptPermission {

  public static final String PROPERTY = "allowCommittedScripts";
  public static final String PARAMETER = "-allow-committed-scripts";

  /** file extensions that make a file a script */
  public static final Set<String> SCRIPT_EXTENSIONS = Set.of("sh", "bash", "zsh", "bat", "cmd", "ps1", "command");

  /** file extensions that make a file a program */
  public static final Set<String> PROGRAM_EXTENSIONS = Set.of("jar", "war", "ear", "class", "exe", "dll", "msi", "so", "dylib");

  /** how long git has to list the files */
  private static final int GIT_TIMEOUT_SECONDS = 60;

  /** how far into a file to look for a Windows PE header */
  private static final int MAX_PE_OFFSET = 64 * 1024;

  /**
   * @param files the scripts and programs in the IG's repository (relative to its folder, with '/', see findScripts)
   * @param root the IG's folder
   * @param ciBuild whether this is the ci-build
   * @param parameter whether the user ran with -allow-committed-scripts
   * @param settingsPath fhir-settings.json (null if it isn't known)
   * @param warn where the messages go (errors too: see the other check)
   */
  public static void check(List<String> files, String root, boolean ciBuild, boolean parameter, String settingsPath, Consumer<String> warn) throws IOException {
    check(files, root, ciBuild, parameter, settingsPath, warn, warn);
  }

  /**
   * As check, with the errors apart: scripts and programs in the root folder that the user hasn't accepted. Those in
   * sub-folders, and those the user has accepted, are warnings. On the ci-build, any in the root folder stop the build
   *
   * @throws FHIRException on the ci-build, when there are scripts or programs in the root folder
   *
   * @param warn where the warnings go
   * @param error where the errors go
   */
  public static void check(List<String> files, String root, boolean ciBuild, boolean parameter, String settingsPath, Consumer<String> warn, Consumer<String> error) throws IOException {
    List<String> inRoot = new ArrayList<>();
    List<String> inSubFolders = new ArrayList<>();
    for (String s : files) {
      (s.contains("/") ? inSubFolders : inRoot).add(s);
    }
    if (!inSubFolders.isEmpty()) {
      warn.accept("The IG's repository has "+count(inSubFolders)+" in sub-folders: "+list(inSubFolders)
          + ". The IG Publisher doesn't run them, but they arrive with every pull: don't run them unless you know what they do. Scripts and programs don't belong in an IG's repository");
    }
    if (inRoot.isEmpty()) {
      return;
    }
    String what = "The IG's repository has "+count(inRoot)+" in its root folder ("+root+"): "+list(inRoot);
    String why = "Scripts and programs don't belong in an IG's repository: they arrive with every pull, and people run them out of habit, "
        + "so anyone who can change the repository can run code on the computer of everyone who builds the IG. Remove them from the repository "
        + "(people who want them can get them from their source, and keep them out of the IG's repository)";
    if (ciBuild) {
      throw new FHIRException(what+". "+why+". The ci-build doesn't build an IG that has these");
    }
    String ciBuildToo = "Note that the ci-build refuses to build an IG that has these, whatever you accept here";
    if (settingsPath != null && IGPermissions.isAllowed(settingsPath, PROPERTY, root)) {
      warn.accept(what+". These are accepted for this IG, as recorded in "+settingsPath+". Their content hasn't been checked. "+ciBuildToo);
      return;
    }
    if (parameter) {
      if (settingsPath != null) {
        IGPermissions.allow(settingsPath, PROPERTY, root);
        warn.accept(what+". These are accepted for this IG, as you said ("+PARAMETER+"): recorded in "+settingsPath+", so you won't be asked again for this IG. Their content hasn't been checked. "+ciBuildToo);
      } else {
        warn.accept(what+". These are accepted for this run, as you said ("+PARAMETER+"). It couldn't be recorded, because the FHIR settings file isn't known. Their content hasn't been checked. "+ciBuildToo);
      }
      return;
    }
    error.accept(what+". "+why+". The ci-build refuses to build an IG that has these, and in a future version of the IG Publisher, the local build will stop here too. "
        + "If you accept these as they are, you can say so now by running the IG Publisher with '"+PARAMETER+"'"
        + (settingsPath != null ? " (recorded in "+settingsPath+", for this IG)" : "")
        + ", and local builds will go on then (but not the ci-build). The IG Publisher doesn't check what they do: accepting them is your decision");
  }

  /**
   * As findScripts(root, log), with nothing said when git can't list the files
   */
  public static List<String> findScripts(String root) throws IOException {
    return findScripts(root, s -> {});
  }

  /**
   * The scripts and programs in the IG's folder that git tracks, relative to the folder, with '/', sorted. When the
   * folder isn't in a git repository, or git can't be run, the ones directly in the folder (not in its sub-folders)
   *
   * @param log told why, when the folder is in a git repository but git couldn't list the files in it (git isn't
   *   installed, or refuses to work there - such as a repository another user owns): then only the root folder is
   *   checked, and files in it that git ignores are reported too
   */
  public static List<String> findScripts(String root, Consumer<String> log) throws IOException {
    Path r = Path.of(root).toAbsolutePath().normalize();
    GitFiles git = gitTrackedFiles(r);
    List<String> files = git.files;
    if (files == null) {
      if (inGitRepository(r)) {
        log.accept("git couldn't list the files in the IG's repository ("+git.problem+"), so the check for committed scripts and programs "
            + "only looks at the files in the IG's root folder, and reports them whether git ignores them or not");
      }
      files = rootFiles(r);
    }
    List<String> res = new ArrayList<>();
    for (String f : files) {
      if (isScriptOrProgram(r.resolve(f))) {
        res.add(f.replace('\\', '/'));
      }
    }
    Collections.sort(res);
    return res;
  }

  /**
   * whether the file is a script or a program: it has a script or program extension, or its content is one (a '#!'
   * line, a native executable or library, a Java class, a jar). One that isn't there isn't
   */
  static boolean isScriptOrProgram(Path file) {
    if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS) || Files.isDirectory(file)) {
      return false; // deleted but still tracked, or a submodule
    }
    String name = file.getFileName().toString();
    int i = name.lastIndexOf('.');
    if (i >= 0) {
      String ext = name.substring(i + 1).toLowerCase(Locale.ROOT);
      if (SCRIPT_EXTENSIONS.contains(ext) || PROGRAM_EXTENSIONS.contains(ext)) {
        return true;
      }
    }
    if (!Files.isRegularFile(file)) {
      return false;
    }
    try {
      byte[] head = readHead(file, 64);
      if (head.length < 2) {
        return false;
      }
      if (head[0] == '#' && head[1] == '!') {
        return true;
      }
      if (head.length >= 4) {
        int magic = ((head[0] & 0xFF) << 24) | ((head[1] & 0xFF) << 16) | ((head[2] & 0xFF) << 8) | (head[3] & 0xFF);
        switch (magic) {
        case 0x7F454C46: // ELF (Linux etc)
        case 0xFEEDFACE: // Mach-O 32 (macOS)
        case 0xFEEDFACF: // Mach-O 64
        case 0xCEFAEDFE: // Mach-O 32, little endian
        case 0xCFFAEDFE: // Mach-O 64, little endian
        case 0xCAFEBABE: // a Java class, or a Mach-O universal binary
          return true;
        case 0x504B0304: // a zip: a jar if it has classes or a manifest
          return isJar(file);
        default:
          break;
        }
      }
      return head[0] == 'M' && head[1] == 'Z' && isWindowsExecutable(file);
    } catch (IOException e) {
      return false;
    }
  }

  /** the first (up to) count bytes of the file */
  private static byte[] readHead(Path file, int count) throws IOException {
    try (InputStream in = Files.newInputStream(file)) {
      return in.readNBytes(count);
    }
  }

  /** 'MZ' is just the DOS stub: a Windows executable (or dll) has a PE header where the stub says (at 0x3C) */
  private static boolean isWindowsExecutable(Path file) throws IOException {
    byte[] head = readHead(file, 0x40);
    if (head.length < 0x40) {
      return false;
    }
    int offset = (head[0x3C] & 0xFF) | ((head[0x3D] & 0xFF) << 8) | ((head[0x3E] & 0xFF) << 16) | ((head[0x3F] & 0xFF) << 24);
    if (offset < 0x40 || offset > MAX_PE_OFFSET) {
      return false;
    }
    byte[] pe = readHead(file, offset + 4);
    return pe.length == offset + 4 && pe[offset] == 'P' && pe[offset + 1] == 'E' && pe[offset + 2] == 0 && pe[offset + 3] == 0;
  }

  /** a zip is a jar if it has a class or a manifest in it (only the names are read, not the content) */
  private static boolean isJar(Path file) {
    try (ZipFile zip = new ZipFile(file.toFile())) {
      Enumeration<? extends ZipEntry> entries = zip.entries();
      while (entries.hasMoreElements()) {
        String n = entries.nextElement().getName();
        if (n.endsWith(".class") || n.equalsIgnoreCase("META-INF/MANIFEST.MF")) {
          return true;
        }
      }
      return false;
    } catch (IOException | RuntimeException e) {
      return false; // not a zip that can be read, so nothing can run it as a jar either
    }
  }

  /** what git said: the files it tracks, or (files is null) why it couldn't list them */
  static class GitFiles {
    final List<String> files;
    final String problem;

    private GitFiles(List<String> files, String problem) {
      this.files = files;
      this.problem = problem;
    }
  }

  /**
   * the files git tracks in the folder (relative to it), or why it couldn't list them: it isn't in a git repository, or
   * git can't be run, or refuses to work there, or took too long
   */
  static GitFiles gitTrackedFiles(Path root) {
    Process p;
    try {
      p = new ProcessBuilder("git", "ls-files", "-z")
          .directory(root.toFile())
          .redirectInput(ProcessBuilder.Redirect.from(nullFile()))
          .start();
    } catch (IOException e) {
      return new GitFiles(null, "git couldn't be run: "+e.getMessage());
    }
    // both read while git runs, so that git can't block writing to a full pipe, and the timeout counts from the start
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    Thread outReader = drain(p.getInputStream(), out);
    Thread errReader = drain(p.getErrorStream(), err);
    try {
      if (!p.waitFor(GIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
        p.destroyForcibly();
        return new GitFiles(null, "git didn't finish within "+GIT_TIMEOUT_SECONDS+" seconds");
      }
      outReader.join(TimeUnit.SECONDS.toMillis(GIT_TIMEOUT_SECONDS));
      errReader.join(TimeUnit.SECONDS.toMillis(GIT_TIMEOUT_SECONDS));
    } catch (InterruptedException e) {
      p.destroyForcibly();
      Thread.currentThread().interrupt();
      return new GitFiles(null, "interrupted");
    }
    if (p.exitValue() != 0) {
      String msg = firstLines(err.toString(StandardCharsets.UTF_8));
      return new GitFiles(null, "git ls-files failed"+(msg.isEmpty() ? "" : ": "+msg));
    }
    List<String> res = new ArrayList<>();
    for (String s : out.toString(StandardCharsets.UTF_8).split("\0")) {
      if (!s.isEmpty()) {
        res.add(s);
      }
    }
    return new GitFiles(res, null);
  }

  /** reads the stream to its end on another thread (one that doesn't keep the publisher running) */
  private static Thread drain(InputStream in, ByteArrayOutputStream dest) {
    Thread t = new Thread(() -> {
      try (InputStream s = in) {
        s.transferTo(dest);
      } catch (IOException e) {
        // the process was stopped
      }
    }, "git ls-files reader");
    t.setDaemon(true);
    t.start();
    return t;
  }

  /** git's message, as one line: its first few lines, joined, and not too long */
  private static String firstLines(String s) {
    StringBuilder b = new StringBuilder();
    int count = 0;
    for (String line : s.split("\n")) {
      String l = line.trim();
      if (!l.isEmpty() && count < 4) {
        if (b.length() > 0) {
          b.append(" ");
        }
        b.append(l);
        count++;
      }
    }
    return b.length() > 500 ? b.substring(0, 500)+"..." : b.toString();
  }

  /** whether the folder, or one it's in, has a .git (a folder, or a file in a worktree or submodule) */
  static boolean inGitRepository(Path folder) {
    for (Path p = folder; p != null; p = p.getParent()) {
      if (Files.exists(p.resolve(".git"), LinkOption.NOFOLLOW_LINKS)) {
        return true;
      }
    }
    return false;
  }

  private static java.io.File nullFile() {
    return new java.io.File(System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows") ? "NUL" : "/dev/null");
  }

  /** the files directly in the folder (not folders, or links to them) */
  static List<String> rootFiles(Path root) throws IOException {
    List<String> res = new ArrayList<>();
    if (!Files.isDirectory(root)) {
      return res;
    }
    try (DirectoryStream<Path> ds = Files.newDirectoryStream(root)) {
      for (Path p : ds) {
        if (!Files.isDirectory(p)) {
          res.add(p.getFileName().toString());
        }
      }
    }
    return res;
  }

  private static String count(List<String> items) {
    return items.size() == 1 ? "a script or program" : items.size()+" scripts or programs";
  }

  private static String list(List<String> items) {
    return String.join(", ", items.size() > 10 ? items.subList(0, 10) : items)+(items.size() > 10 ? ", ..." : "");
  }
}
