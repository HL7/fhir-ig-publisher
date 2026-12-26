package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.apache.commons.lang3.SystemUtils;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The plugin the publisher gives jekyll: jekyll holds on to less, and produces the same. Skipped where there's no jekyll that works like that (4.1 and later) */
class JekyllPluginTest {

  /** says what jekyll still holds when all the pages are rendered */
  private static final String REPORT = """
      Jekyll::Hooks.register :site, :post_render do |site|
        holds = ->(items, field) { items.select { |i| i.instance_variable_get(field) }.map(&:name).sort.join(",") }
        includes = site.inclusions.values
        cached = site.liquid_renderer.cache.keys.grep(/_includes/).map { |k| File.basename(k) }.sort.join(",")
        puts "HELD output:#{holds.(site.pages, :@output)} content:#{holds.(site.pages, :@content)} " \\
             "include:#{holds.(includes, :@content)} parsed:#{holds.(includes, :@template)} cached:#{cached}"
      end
      """;

  private static final String LARGE = "x".repeat(20_000);

  @TempDir
  Path tempDir;
  private Path folder;
  private Path source;

  @BeforeAll
  static void jekyllIsInstalled() throws Exception {
    String version = "";
    if (!SystemUtils.IS_OS_WINDOWS) {
      try {
        Process process = new ProcessBuilder("jekyll", "--version").redirectError(ProcessBuilder.Redirect.DISCARD).start();
        version = new String(process.getInputStream().readAllBytes()).trim();
      } catch (IOException e) {
        // not installed
      }
    }
    assumeTrue(version.startsWith("jekyll 4.") && !version.startsWith("jekyll 4.0."), "needs jekyll 4.1 or later: " + version);
  }

  @BeforeEach
  void site() throws IOException {
    // in safe mode, jekyll finds no includes through a symlink, and on a mac the temp folder is one
    folder = tempDir.toRealPath();
    source = folder.resolve("it's a site");
    write("_includes/once.xhtml", "<p>once {{page.title}}</p>" + LARGE);
    write("_includes/twice.xhtml", "<p>twice {{page.title}} \u00e9</p>" + LARGE);
    write("_includes/small.xhtml", "<p>small {{page.title}}</p>");
    write("_layouts/page.html", "<html>{{content}}</html>");
    write("a.html", "---\ntitle: A\n---\n{% include once.xhtml %}{% include twice.xhtml %}{% include small.xhtml %}");
    write("b.html", "---\ntitle: B\n---\n{% include twice.xhtml %}");
    write("c.md", "---\ntitle: C\nlayout: page\n---\n# {{page.title}}");
    write("plain.css", "p { color: red }");
  }

  @Test
  void theOutputIsTheSame() throws Exception {
    // liquid's cycle tells its uses on a page apart by the parsed template
    write("_includes/cycle.xhtml", "{% cycle include.a, include.b %} " + LARGE);
    write("cycle.html", "---\n---\n{% for i in (1..4) %}{% include cycle.xhtml a='odd' b='even' %}{% endfor %}");
    // jekyll leaves out the front matter of a page that's rendered already, because it has kept its template
    write("relative.html", "---\n---\n{% include_relative page.html %}");
    write("page.html", "---\ntitle: P\n---\npage {{'x' | upcase}}");
    write("z.html", "---\n---\n{% for p in site.pages %}{{p.name}}: {{p.content}}{% endfor %}");
    Map<String, String> expected = files(jekyll("without", PublisherGenerator.JEKYLL_CONFIG));
    assertEquals(8, expected.size());
    assertTrue(expected.get("z.html").contains("a.html: <p>once A</p>"));
    assertEquals("page X", expected.get("relative.html"));
    assertEquals("odd even odd even", expected.get("cycle.html").replace(LARGE, "").trim());
    assertEquals(expected, files(jekyll("with", withPlugin())));
  }

  @Test
  void whatIsNotNeededAgainIsLetGo() throws Exception {
    assertEquals("HELD output:a.html,b.html,c.md content:a.html,b.html,c.md "
        + "include:once.xhtml,small.xhtml,twice.xhtml parsed:once.xhtml,small.xhtml,twice.xhtml cached:once.xhtml,small.xhtml,twice.xhtml",
        report("without", PublisherGenerator.JEKYLL_CONFIG + "plugins: ['%1$s']\nwhitelist: ['%1$s']\n"));
    // c.md has a layout, so what was written is more than its content
    assertEquals("HELD output: content:c.md include:small.xhtml,twice.xhtml parsed:small.xhtml,twice.xhtml cached:small.xhtml,twice.xhtml",
        report("with", withPlugin().replace("']", "', '%1$s']")));
  }

  @Test
  void aPageThatIsAskedForIsReadOnce() throws Exception {
    write("z.html", "---\n---\n{% for p in site.pages %}{{p.name}}{% endfor %}");
    assertTrue(report("with", withPlugin().replace("']", "', '%1$s']")).startsWith("HELD output: content:a.html,b.html,c.md "));
  }

  @Test
  void aFileFromTheLastBuildMakesWayForAFolder() throws Exception {
    write("en/d.html", "---\ntitle: D\n---\n{% include small.xhtml %}");
    Files.writeString(Files.createDirectories(folder.resolve("with")).resolve("en"), "from the last build");
    Map<String, String> res = files(jekyll("with", withPlugin()));
    assertEquals("<p>small D</p>", res.get("en/d.html"));
    assertEquals("<p>twice B \u00e9</p>" + LARGE, res.get("b.html"));
  }

  /** in a folder whose name needs escaping in the configuration */
  private String withPlugin() throws IOException {
    Path plugin = Files.createDirectories(folder.resolve("it's a folder")).resolve("plugin.rb");
    Files.copy(PublisherGenerator.jekyllPlugin().toPath(), plugin);
    return PublisherGenerator.jekyllConfig(plugin.toFile());
  }

  private String report(String name, String config) throws Exception {
    Path plugin = Files.writeString(folder.resolve("report.rb"), REPORT);
    jekyll(name, config.replace("%1$s", plugin.toString()));
    return Files.readAllLines(folder.resolve(name + ".log")).stream().filter(l -> l.startsWith("HELD")).findFirst().orElseThrow();
  }

  private Path jekyll(String name, String config) throws Exception {
    Path destination = folder.resolve(name);
    File log = folder.resolve(name + ".log").toFile();
    Path configFile = Files.writeString(folder.resolve(name + ".yml"), config);
    ProcessBuilder pb = new ProcessBuilder("jekyll", "build", "--safe", "--source", source.toString(), "--config",
        configFile.toString(), "--destination", destination.toString()).redirectErrorStream(true).redirectOutput(log);
    pb.environment().put("JEKYLL_NO_BUNDLER_REQUIRE", "true");
    assertEquals(0, pb.start().waitFor(), () -> read(log.toPath()));
    return destination;
  }

  private Map<String, String> files(Path root) throws IOException {
    Map<String, String> res = new TreeMap<>();
    try (Stream<Path> files = Files.walk(root)) {
      files.filter(Files::isRegularFile).forEach(f -> res.put(root.relativize(f).toString(), read(f)));
    }
    return res;
  }

  private static String read(Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new java.io.UncheckedIOException(e);
    }
  }

  private void write(String name, String content) throws IOException {
    Path file = source.resolve(name);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
  }
}
