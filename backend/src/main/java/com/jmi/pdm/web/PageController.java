package com.jmi.pdm.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Server-rendered shells (Thymeleaf). Data is loaded by the page scripts from the REST API. */
@Controller
public class PageController {

    @GetMapping("/")
    public String root() {
        return "redirect:/dashboard";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/dashboard")
    public String dashboard() {
        return "dashboard";
    }

    @GetMapping("/machines")
    public String machines() {
        return "machines";
    }

    @GetMapping("/machines/{id}")
    public String machine(@PathVariable Long id, Model model) {
        model.addAttribute("machineId", id);
        return "machine-detail";
    }

    @GetMapping("/alerts")
    public String alerts() {
        return "alerts";
    }

    @GetMapping("/maintenance")
    public String maintenance() {
        return "maintenance";
    }
}
