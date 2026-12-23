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

/** The plugin the publisher gives jekyll: jekyll holds on to less, and produces the same. Skipped where there's no jekyll */
class JekyllPluginTest {

  /** says what jekyll still holds when all the pages are rendered */
  private static final String REPORT = """
      Jekyll::Hooks.register :site, :post_render do |site|
        held = site.pages.select { |p| p.instance_variable_get(:@output) }.map(&:name)
        includes = site.inclusions.values.select { |i| i.instance_variable_get(:@template) }.map(&:name)
        cached = site.liquid_renderer.cache.keys
        puts "HELD pages=#{held.sort} includes=#{includes.sort} templates=#{cached.sort}"
      end
      """;

  @TempDir
  Path folder;
  private Path source;

  @BeforeAll
  static void jekyllIsInstalled() throws Exception {
    boolean installed;
    try {
      installed = !SystemUtils.IS_OS_WINDOWS && new ProcessBuilder("jekyll", "--version").redirectErrorStream(true)
          .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor() == 0;
    } catch (IOException e) {
      installed = false;
    }
    assumeTrue(installed, "jekyll isn't installed");
  }

  @BeforeEach
  void site() throws IOException {
    source = folder.resolve("it's a site");
    write("_includes/once.xhtml", "<p>once {{page.title}}</p>");
    write("_includes/often.xhtml", "<p>often {{page.title}} \u00e9</p>");
    write("_layouts/page.html", "<html>{{content}}</html>");
    write("a.html", "---\ntitle: A\n---\n{% include once.xhtml %}{% include often.xhtml %}");
    write("b.html", "---\ntitle: B\n---\n{% include often.xhtml %}");
    write("c.md", "---\ntitle: C\nlayout: page\n---\n# {{page.title}}\n\n{% include often.xhtml %}");
    write("z.html", "---\n---\n{% for p in site.pages %}{{p.name}}: {{p.content}}{% endfor %}");
    write("plain.css", "p { color: red }");
  }

  @Test
  void theOutputIsTheSame() throws Exception {
    Map<String, String> expected = files(jekyll("without", PublisherGenerator.JEKYLL_CONFIG));
    assertEquals(5, expected.size());
    assertTrue(expected.get("z.html").contains("a.html: <p>once A</p><p>often A \u00e9</p>"));
    assertEquals(expected, files(jekyll("with", withPlugin())));
  }

  @Test
  void renderedPagesAndIncludesUsedOnceAreLetGo() throws Exception {
    String all = "HELD pages=[\"a.html\", \"b.html\", \"c.md\", \"z.html\"] includes=[\"often.xhtml\", \"once.xhtml\"]";
    assertTrue(report("without", PublisherGenerator.JEKYLL_CONFIG + "plugins: ['%1$s']\nwhitelist: ['%1$s']\n").startsWith(all));
    assertEquals("HELD pages=[] includes=[\"often.xhtml\"] templates=[\"_includes/often.xhtml\", \"_layouts/page.html\"]",
        report("with", withPlugin().replace("']", "', '%1$s']")));
  }

  @Test
  void aFileFromTheLastBuildMakesWayForAFolder() throws Exception {
    write("en/d.html", "---\ntitle: D\n---\n{% include often.xhtml %}");
    Files.writeString(Files.createDirectories(folder.resolve("with")).resolve("en"), "from the last build");
    Map<String, String> res = files(jekyll("with", withPlugin()));
    assertEquals("<p>often D \u00e9</p>", res.get("en/d.html"));
    assertEquals("<p>once A</p><p>often A \u00e9</p>", res.get("a.html"));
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
