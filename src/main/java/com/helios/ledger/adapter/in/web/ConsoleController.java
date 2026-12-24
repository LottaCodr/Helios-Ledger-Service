package com.helios.ledger.adapter.in.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Entry point for the separately built, read-only operator console. */
@Controller
class ConsoleController {
    @GetMapping({"/console", "/console/"})
    String index() {
        return "forward:/console/index.html";
    }
}
