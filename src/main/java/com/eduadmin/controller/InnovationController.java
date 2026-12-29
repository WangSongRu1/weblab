package com.eduadmin.controller;

import com.eduadmin.common.Result;
import com.eduadmin.common.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.eduadmin.service.InnovationService;

import java.util.Map;

@RestController
@RequestMapping("/api/innovation")
@RequiredArgsConstructor
public class InnovationController {
    private final InnovationService innovationService;

    @GetMapping("/recommend")
    public Result<?> recommend(@RequestParam(required = false) Long studentId) {
        return Result.ok(innovationService.recommend(studentId, UserContext.require()));
    }

    @GetMapping("/profile")
    public Result<?> profile(@RequestParam(required = false) Long studentId) {
        return Result.ok(innovationService.profile(studentId, UserContext.require()));
    }

    @PostMapping("/advice")
    public Result<?> advice(@RequestBody Map<String, Object> body) {
        Long studentId = body.get("studentId") == null ? null : Long.valueOf(body.get("studentId").toString());
        String question = body.get("question") == null ? null : body.get("question").toString();
        return Result.ok(innovationService.advice(question, studentId, UserContext.require()));
    }
}
