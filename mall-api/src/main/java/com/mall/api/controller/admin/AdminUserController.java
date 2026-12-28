package com.mall.api.controller.admin;

import com.mall.api.dto.StatusRequest;
import com.mall.api.security.LoginUser;
import com.mall.api.security.RequireAdmin;
import com.mall.api.service.AdminService;
import com.mall.api.vo.UserVO;
import com.mall.common.result.PageResult;
import com.mall.common.result.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "后台-用户管理")
@RestController
@RequestMapping("/api/admin/users")
@RequireAdmin
public class AdminUserController {

    private final AdminService adminService;

    public AdminUserController(AdminService adminService) {
        this.adminService = adminService;
    }

    @Operation(summary = "用户分页列表")
    @GetMapping
    public R<PageResult<UserVO>> page(@RequestParam(required = false) String keyword,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int size) {
        return R.ok(adminService.users(keyword, page, size));
    }

    @Operation(summary = "封禁/启用用户")
    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        adminService.updateUserStatus(LoginUser.currentUserId(), id, req.status());
        return R.ok();
    }
}
