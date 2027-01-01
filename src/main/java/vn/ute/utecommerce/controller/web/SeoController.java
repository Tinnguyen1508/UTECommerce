package vn.ute.utecommerce.controller.web;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import vn.ute.utecommerce.service.CatalogMarketingService;

@Controller
public class SeoController {
    private final CatalogMarketingService catalog;
    private final String baseUrl;

    public SeoController(CatalogMarketingService catalog,
                         @Value("${app.base-url:http://localhost:8080}") String baseUrl) {
        this.catalog = catalog;
        this.baseUrl = baseUrl.replaceAll("/$", "");
    }

    @GetMapping(value = "/robots.txt", produces = MediaType.TEXT_PLAIN_VALUE)
    @ResponseBody
    public String robots() {
        return "User-agent: *\nAllow: /\nDisallow: /admin/\nDisallow: /account/\nDisallow: /cart\nDisallow: /orders\nDisallow: /licenses\nSitemap: "
            + baseUrl + "/sitemap.xml\n";
    }

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    @ResponseBody
    public ResponseEntity<String> sitemap() {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            .append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">")
            .append("<url><loc>").append(escape(baseUrl)).append("/</loc></url>")
            .append("<url><loc>").append(escape(baseUrl)).append("/explore</loc></url>");
        List<Map<String, Object>> products = catalog.products(null, null, "newest");
        for (Map<String, Object> product : products) {
            xml.append("<url><loc>").append(escape(baseUrl)).append("/products/")
                .append(escape(String.valueOf(product.get("slug")))).append("</loc></url>");
        }
        xml.append("</urlset>");
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(xml.toString());
    }

    private String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&apos;");
    }
}
