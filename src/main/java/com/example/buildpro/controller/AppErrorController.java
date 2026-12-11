package com.example.buildpro.controller;

import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
@Slf4j
@RestController
public class AppErrorController implements ErrorController {

    @RequestMapping("/error")
    public Map<String, Object> handleError(HttpServletRequest request, HttpServletResponse response) {
        int status = response.getStatus();
        log.info("Message : {}, Log_id : {},Error Code :{}","Error Occured","Error0000",status);
        return Map.of(
            "status", status,
            "error", "An error occurred",
            "message", "The requested path caused an error with status code " + status
        );
    }
}
