package org.hl7.fhir.igtools.publisher;

import lombok.Getter;
import org.hl7.fhir.exceptions.FHIRException;
import org.hl7.fhir.model.ModelContext;
import org.hl7.fhir.model.core.formats.JsonParser;
import org.hl7.fhir.model.core.SearchParameter;
import org.hl7.fhir.utilities.CommaSeparatedStringBuilder;
import org.hl7.fhir.utilities.Utilities;
import org.hl7.fhir.utilities.json.model.JsonArray;
import org.hl7.fhir.utilities.json.model.JsonObject;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hl7.fhir.utilities.filesystem.ManagedFileAccess;

public class DataSetInformation {
  @Getter private final JsonObject config;
  @Getter private final List<SearchParameter> allSearchParameters = new ArrayList<>();
  @Getter private final List<SearchParameter> searchParameters = new ArrayList<>();
  @Getter private final List<SearchParameter> columns = new ArrayList<>();


  public DataSetInformation(JsonObject config) {
    this.config = config;
    if (config.has("detail") && !isPlainPageName(config.asString("detail"))) {
      // datasets.js makes links to it in the browser, where nothing checks them
      throw new FHIRException("The dataset 'detail' must be the name of a page in the IG (letters, digits, '-', '_', '.', ending .html): "+config.asString("detail"));
    }
  }

  static boolean isPlainPageName(String s) {
    return s != null && s.matches("[A-Za-z0-9][A-Za-z0-9_\\-.]*\\.html?") && !s.contains("..");
  }

  public void load(String rootDir) throws IOException {
    Map<String, SearchParameter> map = new HashMap<>();
    for (String s : config.getStrings("searches")) {
      String file = Utilities.path(rootDir, s);
      SearchParameter sp;
      try (FileInputStream in = ManagedFileAccess.inStream(file)) {
        sp = (SearchParameter) new JsonParser(ModelContext.fullCoreContext()).parse(in);
      }
      allSearchParameters.add(sp);
      map.put(sp.getCode(), sp);
    }
    for (String s : config.getStrings("parameters")) {
      SearchParameter sp = map.get(s);
      if (sp != null) {
        searchParameters.add(sp);
      }
    }
    for (String s : config.getStrings("columns")) {
      SearchParameter sp = map.get(s);
      if (sp != null) {
        columns.add(sp);
      }
    }
  }

  public String name() {
    return config.asString("name");
  }

  public String buildFragment(String param) {
    switch (param) {
      case "form":
        return buildForm();
      case "results":
        return buildResults();
      case "script" :
        return buildScript();
      case "view" :
        return buildView();
      default:
        throw new Error("Invalid dataset mode "+param);
    }
  }

  private String buildView() {
    return  "  <div id=\"content\">\n" +
            "    <div class=\"loading\">Loading resource...</div>\n" +
            "  </div>\n" +
            "\n" +
            "  <style>\n" +
            "  /* JSON toggle section */\n" +
            ".json-section {\n" +
            "  margin-top: 20px;\n" +
            "  border: 1px solid #ddd;\n" +
            "  border-radius: 4px;\n" +
            "}\n" +
            "\n" +
            ".json-header {\n" +
            "  display: flex;\n" +
            "  justify-content: space-between;\n" +
            "  align-items: center;\n" +
            "  padding: 10px 15px;\n" +
            "  background: #f5f5f5;\n" +
            "  cursor: pointer;\n" +
            "  user-select: none;\n" +
            "}\n" +
            "\n" +
            ".json-header:hover {\n" +
            "  background: #eee;\n" +
            "}\n" +
            "\n" +
            ".json-title {\n" +
            "  font-weight: bold;\n" +
            "}\n" +
            "\n" +
            ".json-toggle {\n" +
            "  color: #0366d6;\n" +
            "}\n" +
            "\n" +
            ".json-content {\n" +
            "  display: none;  /* Hidden by default */\n" +
            "  padding: 15px;\n" +
            "  overflow: auto;\n" +
            "  max-height: 500px;\n" +
            "}\n" +
            "\n" +
            ".json-content.open {\n" +
            "  display: block;  /* Shown when .open class is added */\n" +
            "}\n" +
            "\n" +
            ".raw-json {\n" +
            "  margin: 0;\n" +
            "  white-space: pre-wrap;\n" +
            "  word-wrap: break-word;\n" +
            "  font-size: 12px;\n" +
            "}" +
            "  </style>\n"+
            "  <script src=\""+Utilities.escapeXml(name())+"-data.js\"></script>\n" +
            "  <script src=\"assets/js/datasets.js\"></script>\n" +
            // no inline script: fhir-publisher-scripts.js starts the page (loadResource(getIdParam()))
            "  <div data-ds-detail=\"true\" style=\"display: none\"></div>";
  }

  /**
   * The search page. No inline script: the configuration is in a data- attribute (as json, escaped), and
   * fhir-publisher-scripts.js passes it to datasets.js's init(). The values come from the IG (search parameter codes and
   * titles, the detail page), so they're data, never script text
   */
  private String buildScript() {
    JsonObject cfg = new JsonObject();
    JsonArray params = cfg.forceArray("searchParams");
    for (SearchParameter sp : searchParameters) {
      params.add(sp.getCode());
    }
    JsonArray cols = cfg.forceArray("displayColumns");
    JsonObject idCol = new JsonObject();
    idCol.add("key", "id");
    idCol.add("label", "Code");
    idCol.add("isLink", true);
    cols.add(idCol);
    for (SearchParameter sp : columns) {
      JsonObject col = new JsonObject();
      col.add("key", sp.getCode());
      col.add("label", sp.getTitle());
      cols.add(col);
    }
    if (config.has("detail")) {
      cfg.add("detailPage", config.asString("detail"));
    }
    cfg.add("maxResults", 100);
    return "  <script src=\""+Utilities.escapeXml(name())+"-index.js\"></script>\n" +
        "  <script src=\"assets/js/datasets.js\"></script>\n" +
        "  <div data-ds-config=\""+Utilities.escapeXml(org.hl7.fhir.utilities.json.parser.JsonParser.compose(cfg, false))+"\" style=\"display: none\"></div>\n";
  }

  private String buildForm() {
    StringBuilder b = new StringBuilder();
    b.append(" <form method=\"GET\" id=\"searchForm\">\n" +
            "   <table class=\"grid\"><tr>\r\n");
    for (SearchParameter sp : searchParameters) {
      // the values come from the IG: escaped
      String code = Utilities.escapeXml(sp.getCode());
      b.append("<td><label for=\"" + Utilities.escapeXml(code) + "\">" + Utilities.escapeXml(sp.getTitle()) + "</label><input name=\"" + Utilities.escapeXml(code) + "\" id=\"" + Utilities.escapeXml(code) + "\" placeholder=\"" + Utilities.escapeXml(sp.getDescription()) + "\" type=\"text\"/></td>\r\n");
    }
    b.append("<td><button type=\"submit\">Search</button></td></tr></table>\n" +
            "  </form>");
    return b.toString();
  }

  private String buildResults() {
    return "<div class=\"results\">\n" +
            "    <div class=\"results-header\">\n" +
            "      <span id=\"totalCount\" class=\"total-count\"></span>\n" +
            "      <span id=\"searchTime\" class=\"search-time\"></span>\n" +
            "    </div>\n" +
            "    <div id=\"resultsBody\" class=\"results-body\">\n" +
            "      <div class=\"empty-state\">Enter search criteria above to find items</div>\n" +
            "    </div>\n" +
            "  </div>";
  }

}
