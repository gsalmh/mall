package com.mall.api.controller.admin;

import com.mall.api.security.RequireAdmin;
import com.mall.api.service.AdminService;
import com.mall.api.vo.DashboardVO;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "后台-仪表盘")
@RestController
@RequestMapping("/api/admin/dashboard")
@RequireAdmin
public class AdminDashboardController {

    private final AdminService adminService;

    public AdminDashboardController(AdminService adminService) {
        this.adminService = adminService;
    }

    @Operation(summary = "仪表盘统计")
    @GetMapping
    public R<DashboardVO> dashboard() {
        return R.ok(adminService.dashboard());
    }
}
