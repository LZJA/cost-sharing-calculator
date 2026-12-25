package com.costsharing.calculator.ledger;

import com.costsharing.calculator.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 记账本与共享成员/微信邀请接口。
 */
@RestController
@RequestMapping("/ledger")
@RequiredArgsConstructor
public class LedgerBookController {

    private final LedgerBookService bookService;

    @GetMapping("/books")
    public ApiResponse<List<LedgerDtos.BookSummary>> listBooks() {
        return ApiResponse.success(bookService.listBooks());
    }

    @PostMapping("/books")
    public ApiResponse<LedgerDtos.BookSummary> createBook(
            @Valid @RequestBody LedgerDtos.CreateBookRequest request,
            @RequestHeader(value = "X-Client-Env-Version", required = false) String envVersion,
            @RequestHeader(value = "X-Client-Platform", required = false) String platform,
            @RequestHeader(value = "X-Client-Scene", required = false) String scene,
            @RequestHeader(value = "X-Client-Host", required = false) String host) {
        try {
            return ApiResponse.success(bookService.createBook(request, envVersion, platform, scene, host));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/books/{id}")
    public ApiResponse<LedgerDtos.BookSummary> updateBook(
            @PathVariable Long id,
            @Valid @RequestBody LedgerDtos.UpdateBookRequest request) {
        try {
            return ApiResponse.success(bookService.updateBook(id, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/books/{id}")
    public ApiResponse<Void> deleteBook(@PathVariable Long id) {
        bookService.deleteBook(id);
        return ApiResponse.success();
    }

    @GetMapping("/books/{id}/members")
    public ApiResponse<LedgerDtos.BookMembersResponse> getMembers(@PathVariable Long id) {
        return ApiResponse.success(bookService.getMembers(id));
    }

    @PostMapping("/books/{id}/invitations")
    public ApiResponse<LedgerDtos.BookInviteLink> createInvitation(
            @PathVariable Long id,
            @RequestHeader(value = "X-Client-Env-Version", required = false) String envVersion,
            @RequestHeader(value = "X-Client-Platform", required = false) String platform,
            @RequestHeader(value = "X-Client-Scene", required = false) String scene,
            @RequestHeader(value = "X-Client-Host", required = false) String host) {
        return ApiResponse.success(bookService.createInvitation(id, envVersion, platform, scene, host));
    }

    @DeleteMapping("/books/{id}/invitations/{inviteId}")
    public ApiResponse<Void> revokeInvitation(@PathVariable Long id, @PathVariable Long inviteId) {
        bookService.revokeInvitation(id, inviteId);
        return ApiResponse.success();
    }

    @DeleteMapping("/books/{id}/members/{accountId}")
    public ApiResponse<Void> removeMember(@PathVariable Long id, @PathVariable Long accountId) {
        bookService.removeMember(id, accountId);
        return ApiResponse.success();
    }

    @PostMapping("/books/{id}/leave")
    public ApiResponse<Void> leaveBook(@PathVariable Long id) {
        bookService.leaveBook(id);
        return ApiResponse.success();
    }

    @GetMapping("/invitations/{token}")
    public ApiResponse<LedgerDtos.BookInvitePreview> previewInvitation(@PathVariable String token) {
        return ApiResponse.success(bookService.previewInvitation(token));
    }

    @PostMapping("/invitations/{token}/accept")
    public ApiResponse<LedgerDtos.BookAcceptResult> acceptInvitation(
            @PathVariable String token,
            @RequestHeader(value = "X-Client-Env-Version", required = false) String envVersion,
            @RequestHeader(value = "X-Client-Platform", required = false) String platform,
            @RequestHeader(value = "X-Client-Scene", required = false) String scene,
            @RequestHeader(value = "X-Client-Host", required = false) String host) {
        return ApiResponse.success(bookService.acceptInvitation(token, envVersion, platform, scene, host));
    }
}
