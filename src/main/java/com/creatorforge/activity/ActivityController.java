
package com.creatorforge.activity;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/activity")
public class ActivityController {

    private final ActivityService activityService;

    public ActivityController(ActivityService activityService) {
        this.activityService = activityService;
    }

    @GetMapping
    public List<ActivityDtos.ActivityResponse> getRecentActivity(
            Authentication authentication,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return activityService.getRecentActivity(
                authentication.getName(),
                limit
        );
    }
}
