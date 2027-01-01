package vn.ute.utecommerce.controller.web;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import vn.ute.utecommerce.service.DashboardService;

@Controller
public class DashboardController {
    private final DashboardService dashboard;
    private final JdbcTemplate jdbc;
    public DashboardController(DashboardService dashboard, JdbcTemplate jdbc) { this.dashboard = dashboard; this.jdbc = jdbc; }

    @GetMapping("/admin/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("categories", jdbc.queryForList("select id, name from categories where active=true order by name"));
        return "admin-dashboard";
    }

    @GetMapping("/admin/api/dashboard")
    @ResponseBody
    public Map<String, Object> snapshot(@RequestParam(required = false) LocalDate from,
                                        @RequestParam(required = false) LocalDate to,
                                        @RequestParam(required = false) Long categoryId,
                                        @RequestParam(required = false) String channel,
                                        @RequestParam(defaultValue = "ALL") String origin) {
        return dashboard.snapshot(from, to, categoryId, channel, origin);
    }
}
