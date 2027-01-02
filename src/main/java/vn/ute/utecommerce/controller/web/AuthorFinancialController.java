package vn.ute.utecommerce.controller.web;

import java.time.LocalDate;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import vn.ute.utecommerce.service.AuthorFinancialService;

@Controller
public class AuthorFinancialController {
    private final AuthorFinancialService financial;

    public AuthorFinancialController(AuthorFinancialService financial) {
        this.financial = financial;
    }

    @GetMapping("/author/financial")
    public String page(Model model) {
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("defaultFrom", LocalDate.now().minusDays(29));
        return "author-financial";
    }

    @GetMapping("/author/api/financial")
    @ResponseBody
    public Map<String, Object> snapshot(Authentication auth,
                                        @RequestParam(required = false) LocalDate from,
                                        @RequestParam(required = false) LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        try {
            return financial.snapshot(auth.getName(), start, end);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }
}
