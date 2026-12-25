package com.costsharing.calculator.ledger;

import com.costsharing.calculator.analytics.AnalyticsExcludedAccountRepository;
import com.costsharing.calculator.auth.AccessException;
import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.auth.AuthService;
import com.costsharing.calculator.auth.CompanionRepository;
import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.auth.Tokens;
import com.costsharing.calculator.entity.Calculator;
import com.costsharing.calculator.repository.CalculatorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 记账本（个人默认账本 + 共享账本）、成员管理与微信邀请核心服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerBookService {

    public static final String DEFAULT_PERSONAL_BOOK_NAME = "个人账本";
    public static final String DEFAULT_PERSONAL_BOOK_ICON = "📒";
    public static final String DEFAULT_SHARED_BOOK_ICON = "💑";

    private static final Set<String> REAL_WECHAT_PLATFORMS = Set.of("ios", "android", "ohos", "mac", "windows");
    private static final Set<Integer> BLOCKED_WECHAT_SCENES = Set.of(1129, 1154);

    private final LedgerBookRepository bookRepository;
    private final LedgerBookMemberRepository memberRepository;
    private final LedgerBookInvitationRepository invitationRepository;
    private final LedgerEntryRepository entryRepository;
    private final LedgerBudgetRepository budgetRepository;
    private final LedgerCustomCategoryRepository customCategoryRepository;
    private final LedgerTemplateRepository templateRepository;
    private final LedgerSettlementRepository settlementRepository;
    private final AccountRepository accountRepository;
    private final CalculatorRepository calculatorRepository;
    private final CompanionRepository companionRepository;
    private final AnalyticsExcludedAccountRepository excludedAccountRepository;

    public record AccessibleBook(LedgerBook book, String currentRole) {
        public boolean isOwner() {
            return LedgerBookMember.ROLE_OWNER.equals(currentRole);
        }
    }

    /**
     * 确保账号拥有唯一的个人默认账本，并将历史 book_id 为空的记账流水自动归入该个人账本。
     */
    @Transactional
    public LedgerBook ensurePersonalBook(Long accountId) {
        LedgerBook book = bookRepository.findFirstByOwnerIdAndPersonalTrueOrderByIdAsc(accountId).orElse(null);
        if (book == null) {
            accountRepository.lockById(accountId);
            book = bookRepository.findFirstByOwnerIdAndPersonalTrueOrderByIdAsc(accountId).orElse(null);
            if (book == null) {
                LedgerBook created = new LedgerBook();
                created.setName(DEFAULT_PERSONAL_BOOK_NAME);
                created.setIcon(DEFAULT_PERSONAL_BOOK_ICON);
                created.setOwnerId(accountId);
                created.setPersonal(true);
                book = bookRepository.save(created);

                LedgerBookMember ownerMember = new LedgerBookMember();
                ownerMember.setBookId(book.getId());
                ownerMember.setAccountId(accountId);
                ownerMember.setRole(LedgerBookMember.ROLE_OWNER);
                memberRepository.save(ownerMember);
            }
        } else if (!memberRepository.existsByBookIdAndAccountId(book.getId(), accountId)) {
            LedgerBookMember ownerMember = new LedgerBookMember();
            ownerMember.setBookId(book.getId());
            ownerMember.setAccountId(accountId);
            ownerMember.setRole(LedgerBookMember.ROLE_OWNER);
            memberRepository.save(ownerMember);
        }

        if (entryRepository.existsByAccountIdAndBookIdIsNull(accountId)) {
            int migrated = entryRepository.assignBookIdForLegacyEntries(accountId, book.getId());
            if (migrated > 0) {
                log.info("已自动迁移历史个人记账流水: accountId={}, bookId={}, count={}", accountId, book.getId(), migrated);
            }
        }
        return book;
    }

    /**
     * 解析当前账号可访问的账本。bookId 为空时默认返回个人账本（兼容旧版小程序）。
     */
    @Transactional
    public AccessibleBook resolveAccessibleBook(Long bookId) {
        Long accountId = CurrentAccount.id();
        if (bookId == null) {
            LedgerBook personal = ensurePersonalBook(accountId);
            return new AccessibleBook(personal, LedgerBookMember.ROLE_OWNER);
        }

        LedgerBook book = bookRepository.findById(bookId)
                .orElseThrow(() -> new AccessException(404, "账本不存在或无权访问"));
        if (book.isPersonal()) {
            if (!Objects.equals(book.getOwnerId(), accountId)) {
                throw new AccessException(404, "账本不存在或无权访问");
            }
            if (entryRepository.existsByAccountIdAndBookIdIsNull(accountId)) {
                entryRepository.assignBookIdForLegacyEntries(accountId, book.getId());
            }
            return new AccessibleBook(book, LedgerBookMember.ROLE_OWNER);
        }

        if (Objects.equals(book.getOwnerId(), accountId)) {
            return new AccessibleBook(book, LedgerBookMember.ROLE_OWNER);
        }
        LedgerBookMember member = memberRepository.findByBookIdAndAccountId(bookId, accountId)
                .orElseThrow(() -> new AccessException(404, "账本不存在或无权访问"));
        return new AccessibleBook(book, member.getRole());
    }

    @Transactional
    public LedgerBook requireOwner(Long bookId) {
        AccessibleBook access = resolveAccessibleBook(bookId);
        if (!access.isOwner()) {
            throw new AccessException(403, "仅账本创建者可执行此操作");
        }
        return access.book();
    }

    @Transactional
    public List<LedgerDtos.BookSummary> listBooks() {
        Long accountId = CurrentAccount.id();
        LedgerBook personal = ensurePersonalBook(accountId);

        List<LedgerBookMember> myMemberships = memberRepository.findByAccountIdOrderByJoinedAtAscIdAsc(accountId);
        LinkedHashSet<Long> bookIds = new LinkedHashSet<>();
        bookIds.add(personal.getId());
        for (LedgerBookMember m : myMemberships) {
            bookIds.add(m.getBookId());
        }

        List<LedgerBook> books = bookRepository.findByIdIn(bookIds);
        books.sort(Comparator
                .comparing(LedgerBook::isPersonal).reversed()
                .thenComparing(LedgerBook::getId, Comparator.reverseOrder()));

        return toBookSummaries(books, accountId);
    }

    @Transactional(readOnly = true)
    public List<LedgerBook> listAccessibleBookEntitiesReadOnly(Long accountId, LedgerBook ensuredBook) {
        LinkedHashSet<Long> bookIds = new LinkedHashSet<>();
        if (ensuredBook != null && ensuredBook.getId() != null) {
            bookIds.add(ensuredBook.getId());
        }
        if (accountId != null) {
            bookRepository.findFirstByOwnerIdAndPersonalTrueOrderByIdAsc(accountId)
                    .ifPresent(b -> bookIds.add(b.getId()));
            for (LedgerBookMember m : memberRepository.findByAccountIdOrderByJoinedAtAscIdAsc(accountId)) {
                bookIds.add(m.getBookId());
            }
        }
        if (bookIds.isEmpty()) return List.of();
        List<LedgerBook> books = new ArrayList<>(bookRepository.findByIdIn(bookIds));
        books.sort(Comparator
                .comparing(LedgerBook::isPersonal).reversed()
                .thenComparing(LedgerBook::getId, Comparator.reverseOrder()));
        return books;
    }

    @Transactional(readOnly = true)
    public Map<Long, Integer> countMembersByBookIds(Collection<Long> bookIds) {
        if (bookIds == null || bookIds.isEmpty()) return Map.of();
        Map<Long, Integer> counts = new HashMap<>();
        for (LedgerBookMember m : memberRepository.findByBookIdInOrderByJoinedAtAscIdAsc(bookIds)) {
            counts.merge(m.getBookId(), 1, Integer::sum);
        }
        return counts;
    }

    @Transactional
    public LedgerDtos.BookSummary createBook(LedgerDtos.CreateBookRequest request) {
        return createBook(request, null, null, null, null);
    }

    @Transactional
    public LedgerDtos.BookSummary createBook(
            LedgerDtos.CreateBookRequest request,
            String envVersion,
            String platform,
            String scene,
            String host) {
        Long accountId = CurrentAccount.id();
        assertRealWeChatClientForBookCreation(accountId, envVersion, platform, scene, host);
        ensurePersonalBook(accountId);

        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("请填写账本名称");
        }
        String icon = (request.getIcon() == null || request.getIcon().isBlank())
                ? DEFAULT_SHARED_BOOK_ICON
                : request.getIcon().trim();

        Long calcId = request.getDefaultCalculatorId();
        if (calcId != null) {
            validateAccessibleCalculator(calcId, accountId);
        }

        LedgerBook book = new LedgerBook();
        book.setName(name);
        book.setIcon(icon);
        book.setAvatar(AuthService.normalizeAvatarUrl(request.getAvatar()));
        book.setOwnerId(accountId);
        book.setPersonal(false);
        book.setDefaultCalculatorId(calcId);
        book.setBackground(normalizeBackground(request.getBackground()));
        book.setEnableBackground(request.getEnableBackground() == null || Boolean.TRUE.equals(request.getEnableBackground()));
        book = bookRepository.save(book);

        LedgerBookMember ownerMember = new LedgerBookMember();
        ownerMember.setBookId(book.getId());
        ownerMember.setAccountId(accountId);
        ownerMember.setRole(LedgerBookMember.ROLE_OWNER);
        memberRepository.save(ownerMember);

        log.info("创建共享账本: bookId={}, ownerId={}, name={}", book.getId(), accountId, name);
        return toBookSummaries(List.of(book), accountId).get(0);
    }

    @Transactional
    public LedgerDtos.BookSummary updateBook(Long bookId, LedgerDtos.UpdateBookRequest request) {
        lockBook(bookId);
        LedgerBook book = requireOwner(bookId);
        Long accountId = CurrentAccount.id();

        if (request.getName() != null) {
            String trimmed = request.getName().trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("账本名称不能为空");
            }
            book.setName(trimmed);
        }
        if (request.getIcon() != null && !request.getIcon().isBlank()) {
            book.setIcon(request.getIcon().trim());
        }
        if (Boolean.TRUE.equals(request.getClearAvatar())) {
            book.setAvatar(null);
        } else if (request.getAvatar() != null) {
            book.setAvatar(AuthService.normalizeAvatarUrl(request.getAvatar()));
        }
        if (Boolean.TRUE.equals(request.getClearDefaultCalculator())) {
            book.setDefaultCalculatorId(null);
        } else if (request.getDefaultCalculatorId() != null) {
            validateAccessibleCalculator(request.getDefaultCalculatorId(), accountId);
            book.setDefaultCalculatorId(request.getDefaultCalculatorId());
        }
        if (Boolean.TRUE.equals(request.getClearBackground())) {
            book.setBackground(null);
        } else if (request.getBackground() != null) {
            book.setBackground(normalizeBackground(request.getBackground()));
        }
        if (request.getEnableBackground() != null) {
            book.setEnableBackground(request.getEnableBackground());
        }

        book = bookRepository.save(book);
        return toBookSummaries(List.of(book), accountId).get(0);
    }

    @Transactional
    public void deleteBook(Long bookId) {
        lockBook(bookId);
        LedgerBook book = requireOwner(bookId);
        if (book.isPersonal()) {
            throw new AccessException(400, "个人默认账本不能解散");
        }
        entryRepository.deleteByBookId(bookId);
        budgetRepository.deleteByBookId(bookId);
        customCategoryRepository.deleteByBookId(bookId);
        templateRepository.deleteByBookId(bookId);
        settlementRepository.deleteByBookId(bookId);
        memberRepository.deleteByBookId(bookId);
        invitationRepository.deleteByBookId(bookId);
        bookRepository.delete(book);
        log.info("解散共享账本: bookId={}, ownerId={}", bookId, CurrentAccount.id());
    }

    @Transactional
    public LedgerDtos.BookMembersResponse getMembers(Long bookId) {
        AccessibleBook access = resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        Long accountId = CurrentAccount.id();
        LedgerDtos.BookSummary summary = toBookSummaries(List.of(book), accountId).get(0);

        List<LedgerBookInvitation> activeInvites = access.isOwner()
                ? invitationRepository.findByBookIdOrderByIdDesc(bookId).stream()
                .filter(i -> !i.isRevoked() && i.getAcceptedBy() == null && i.getExpiresAt().isAfter(Instant.now()))
                .toList()
                : List.of();

        return new LedgerDtos.BookMembersResponse(
                summary,
                summary.members(),
                activeInvites,
                access.currentRole()
        );
    }

    @Transactional
    public LedgerDtos.BookInviteLink createInvitation(Long bookId) {
        lockBook(bookId);
        LedgerBook book = requireOwner(bookId);
        if (book.isPersonal()) {
            throw new AccessException(400, "个人账本不支持共享，请先新建共享账本");
        }
        String token = Tokens.create();
        LedgerBookInvitation invite = new LedgerBookInvitation();
        invite.setBookId(bookId);
        invite.setTokenHash(Tokens.hash(token));
        invite.setExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        invitationRepository.save(invite);
        return new LedgerDtos.BookInviteLink(invite.getId(), token, invite.getExpiresAt());
    }

    @Transactional
    public void revokeInvitation(Long bookId, Long inviteId) {
        lockBook(bookId);
        requireOwner(bookId);
        LedgerBookInvitation invite = invitationRepository.findById(inviteId)
                .filter(i -> i.getBookId().equals(bookId))
                .orElseThrow(this::invalidInvite);
        invite.setRevoked(true);
        invitationRepository.save(invite);
    }

    @Transactional
    public void removeMember(Long bookId, Long targetAccountId) {
        lockBook(bookId);
        LedgerBook book = requireOwner(bookId);
        if (book.isPersonal()) {
            throw new AccessException(400, "个人账本不能移除成员");
        }
        if (Objects.equals(book.getOwnerId(), targetAccountId)) {
            throw new AccessException(400, "不能移除账本创建者");
        }
        memberRepository.deleteByBookIdAndAccountId(bookId, targetAccountId);
        // 防止被移除的人通过已拿到的旧邀请再次加入；历史记账流水保留。
        invitationRepository.revokeAll(bookId);
        log.info("移除共享账本成员: bookId={}, removedAccountId={}", bookId, targetAccountId);
    }

    @Transactional
    public void leaveBook(Long bookId) {
        lockBook(bookId);
        AccessibleBook access = resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        if (book.isPersonal()) {
            throw new AccessException(400, "个人默认账本不能退出");
        }
        if (access.isOwner()) {
            throw new AccessException(400, "账本创建者不能直接退出，如需结束共享可解散账本");
        }
        memberRepository.deleteByBookIdAndAccountId(bookId, CurrentAccount.id());
        log.info("成员主动退出共享账本: bookId={}, accountId={}", bookId, CurrentAccount.id());
    }

    public LedgerDtos.BookInvitePreview previewInvitation(String token) {
        Long accountId = CurrentAccount.id();
        LedgerBookInvitation invite = findInviteByToken(token);
        if (!isReturningMember(invite, accountId)) {
            validateInvite(invite);
        }
        LedgerBook book = bookRepository.findById(invite.getBookId()).orElseThrow(this::invalidInvite);
        String ownerName = accountRepository.findById(book.getOwnerId())
                .map(Account::getDisplayName)
                .orElse("创建者");
        List<LedgerBookMember> members = memberRepository.findByBookIdOrderByJoinedAtAscIdAsc(book.getId());
        boolean joined = Objects.equals(book.getOwnerId(), accountId)
                || members.stream().anyMatch(m -> Objects.equals(m.getAccountId(), accountId));
        return new LedgerDtos.BookInvitePreview(
                book.getId(),
                book.getName(),
                book.getIcon(),
                ownerName,
                Math.max(1, members.size()),
                joined,
                book.getAvatar()
        );
    }

    @Transactional
    public LedgerDtos.BookAcceptResult acceptInvitation(String token) {
        if (token == null || token.length() != 43) {
            throw invalidInvite();
        }
        Long accountId = CurrentAccount.id();
        String hash = Tokens.hash(token);
        Long bookId = invitationRepository.findBookIdByHash(hash).orElseThrow(this::invalidInvite);
        lockBook(bookId);
        LedgerBookInvitation invite = invitationRepository.lockByHash(hash).orElseThrow(this::invalidInvite);
        LedgerBook book = bookRepository.findById(bookId).orElseThrow(this::invalidInvite);
        if (book.isPersonal()) {
            throw invalidInvite();
        }
        if (isReturningMember(invite, accountId)) {
            return new LedgerDtos.BookAcceptResult(book.getId(), book.getName());
        }
        validateInvite(invite);
        if (Objects.equals(book.getOwnerId(), accountId)
                || memberRepository.existsByBookIdAndAccountId(bookId, accountId)) {
            // 已是成员不消耗留给其他同伴的邀请。
            return new LedgerDtos.BookAcceptResult(book.getId(), book.getName());
        }
        LedgerBookMember member = new LedgerBookMember();
        member.setBookId(bookId);
        member.setAccountId(accountId);
        member.setRole(LedgerBookMember.ROLE_MEMBER);
        memberRepository.save(member);

        invite.setAcceptedBy(accountId);
        invitationRepository.save(invite);
        log.info("接受共享账本邀请: bookId={}, accountId={}", bookId, accountId);
        return new LedgerDtos.BookAcceptResult(book.getId(), book.getName());
    }

    public String resolveCalculatorName(Long calculatorId) {
        if (calculatorId == null) return null;
        return calculatorRepository.findById(calculatorId).map(Calculator::getName).orElse(null);
    }

    public Map<Long, String> resolveAccountNames(Collection<Long> accountIds) {
        if (accountIds == null || accountIds.isEmpty()) return Map.of();
        Map<Long, String> map = new HashMap<>();
        accountRepository.findAllById(accountIds).forEach(a -> map.put(a.getId(), a.getDisplayName()));
        return map;
    }

    public Map<Long, String> resolveAccountAvatars(Collection<Long> accountIds) {
        if (accountIds == null || accountIds.isEmpty()) return Map.of();
        Map<Long, String> map = new HashMap<>();
        accountRepository.findAllById(accountIds).forEach(a -> {
            if (a.getAvatar() != null && !a.getAvatar().isBlank()) {
                map.put(a.getId(), a.getAvatar());
            }
        });
        return map;
    }

    public List<LedgerBookMember> findBookMembers(Long bookId) {
        return memberRepository.findByBookIdOrderByJoinedAtAscIdAsc(bookId);
    }

    /** 查询账号可访问的所有账本 ID（只读，不触发写操作）。 */
    public Set<Long> findAccessibleBookIds(Long accountId) {
        if (accountId == null) return Collections.emptySet();
        Set<Long> ids = new LinkedHashSet<>();
        bookRepository.findFirstByOwnerIdAndPersonalTrueOrderByIdAsc(accountId)
                .ifPresent(book -> ids.add(book.getId()));
        for (LedgerBookMember member : memberRepository.findByAccountIdOrderByJoinedAtAscIdAsc(accountId)) {
            if (member.getBookId() != null) ids.add(member.getBookId());
        }
        return ids;
    }

    private List<LedgerDtos.BookSummary> toBookSummaries(List<LedgerBook> books, Long currentAccountId) {
        if (books.isEmpty()) return List.of();
        List<Long> bookIds = books.stream().map(LedgerBook::getId).toList();
        List<LedgerBookMember> allMembers = memberRepository.findByBookIdInOrderByJoinedAtAscIdAsc(bookIds);
        Map<Long, List<LedgerBookMember>> membersByBook = allMembers.stream()
                .collect(Collectors.groupingBy(LedgerBookMember::getBookId));

        Set<Long> accountIds = new HashSet<>();
        Set<Long> calcIds = new HashSet<>();
        for (LedgerBook b : books) {
            accountIds.add(b.getOwnerId());
            if (b.getDefaultCalculatorId() != null) {
                calcIds.add(b.getDefaultCalculatorId());
            }
        }
        for (LedgerBookMember m : allMembers) {
            accountIds.add(m.getAccountId());
        }

        Map<Long, String> accountNames = resolveAccountNames(accountIds);
        Map<Long, String> accountAvatars = resolveAccountAvatars(accountIds);
        Map<Long, Calculator> calcMap = calcIds.isEmpty()
                ? Map.of()
                : calculatorRepository.findAllById(calcIds).stream()
                .collect(Collectors.toMap(Calculator::getId, Function.identity()));

        List<LedgerDtos.BookSummary> result = new ArrayList<>();
        for (LedgerBook book : books) {
            List<LedgerBookMember> rawMembers = membersByBook.getOrDefault(book.getId(), List.of());
            List<LedgerDtos.BookMemberView> views = new ArrayList<>();
            boolean hasOwnerRow = false;
            for (LedgerBookMember m : rawMembers) {
                boolean isOwner = Objects.equals(book.getOwnerId(), m.getAccountId());
                if (isOwner) hasOwnerRow = true;
                views.add(new LedgerDtos.BookMemberView(
                        m.getAccountId(),
                        accountNames.getOrDefault(m.getAccountId(), "微信用户"),
                        isOwner ? LedgerBookMember.ROLE_OWNER : LedgerBookMember.ROLE_MEMBER,
                        m.getJoinedAt(),
                        accountAvatars.get(m.getAccountId())
                ));
            }
            if (!hasOwnerRow) {
                views.add(0, new LedgerDtos.BookMemberView(
                        book.getOwnerId(),
                        accountNames.getOrDefault(book.getOwnerId(), "微信用户"),
                        LedgerBookMember.ROLE_OWNER,
                        Instant.now(),
                        accountAvatars.get(book.getOwnerId())
                ));
            }
            views.sort(Comparator
                    .comparing((LedgerDtos.BookMemberView v) -> !LedgerBookMember.ROLE_OWNER.equals(v.role()))
                    .thenComparing(LedgerDtos.BookMemberView::joinedAt));

            String currentRole = Objects.equals(book.getOwnerId(), currentAccountId)
                    ? LedgerBookMember.ROLE_OWNER
                    : LedgerBookMember.ROLE_MEMBER;
            Calculator calc = book.getDefaultCalculatorId() != null ? calcMap.get(book.getDefaultCalculatorId()) : null;
            Long calcId = calc != null ? calc.getId() : null;
            String calcName = calc != null ? calc.getName() : null;

            result.add(new LedgerDtos.BookSummary(
                    book.getId(),
                    book.getName(),
                    book.getIcon(),
                    book.isPersonal(),
                    book.getOwnerId(),
                    accountNames.getOrDefault(book.getOwnerId(), "微信用户"),
                    currentRole,
                    views.size(),
                    views,
                    calcId,
                    calcName,
                    book.getBackground(),
                    !Boolean.FALSE.equals(book.getEnableBackground()),
                    book.getAvatar()
            ));
        }
        return result;
    }

    private void assertRealWeChatClientForBookCreation(
            Long accountId,
            String envVersion,
            String platform,
            String scene,
            String host) {
        if (accountId != null && excludedAccountRepository.existsById(accountId)) {
            log.warn("拦截已标记机器/排除账号新建共享账本: accountId={}", accountId);
            throw new AccessException(403, "当前账号暂不支持新建共享账本");
        }
        String normEnv = envVersion == null ? "" : envVersion.trim().toLowerCase(Locale.ROOT);
        if (!normEnv.isEmpty() && !"release".equals(normEnv)) {
            log.warn("拦截非正式版环境新建共享账本: accountId={}, envVersion={}, platform={}, scene={}",
                    accountId, normEnv, platform, scene);
            throw new AccessException(403, "当前环境不支持新建共享账本");
        }
        String normPlatform = platform == null ? "" : platform.trim().toLowerCase(Locale.ROOT);
        if (!normPlatform.isEmpty() && !REAL_WECHAT_PLATFORMS.contains(normPlatform)) {
            log.warn("拦截非真实微信设备平台新建共享账本: accountId={}, platform={}, envVersion={}",
                    accountId, normPlatform, normEnv);
            throw new AccessException(403, "当前环境不支持新建共享账本");
        }
        String normHost = host == null ? "" : host.trim().toLowerCase(Locale.ROOT);
        if (!normHost.isEmpty() && !"wechat".equals(normHost)) {
            log.warn("拦截非微信宿主新建共享账本: accountId={}, host={}", accountId, normHost);
            throw new AccessException(403, "当前环境不支持新建共享账本");
        }
        String normScene = scene == null ? "" : scene.trim();
        if (!normScene.isEmpty()) {
            try {
                int sceneCode = Integer.parseInt(normScene);
                if (sceneCode <= 0 || BLOCKED_WECHAT_SCENES.contains(sceneCode)) {
                    log.warn("拦截受限/爬虫场景新建共享账本: accountId={}, scene={}", accountId, sceneCode);
                    throw new AccessException(403, "当前环境不支持新建共享账本");
                }
            } catch (NumberFormatException e) {
                log.warn("拦截异常场景值新建共享账本: accountId={}, scene={}", accountId, normScene);
                throw new AccessException(403, "当前环境不支持新建共享账本");
            }
        }
    }

    private String normalizeBackground(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : LedgerSupport.trimToMax(trimmed, 500);
    }

    private void validateAccessibleCalculator(Long calculatorId, Long accountId) {
        Calculator calc = calculatorRepository.findById(calculatorId)
                .orElseThrow(() -> new AccessException(404, "关联的分账计算器不存在或无权访问"));
        if (!Objects.equals(calc.getOwnerId(), accountId)
                && !companionRepository.existsByCalculatorIdAndAccountId(calculatorId, accountId)) {
            throw new AccessException(404, "关联的分账计算器不存在或无权访问");
        }
    }

    private LedgerBookInvitation findInviteByToken(String token) {
        if (token == null || token.length() != 43) {
            throw invalidInvite();
        }
        return invitationRepository.findByTokenHash(Tokens.hash(token)).orElseThrow(this::invalidInvite);
    }

    private boolean isReturningMember(LedgerBookInvitation invite, Long accountId) {
        return !invite.isRevoked()
                && Objects.equals(invite.getAcceptedBy(), accountId)
                && memberRepository.existsByBookIdAndAccountId(invite.getBookId(), accountId);
    }

    private void validateInvite(LedgerBookInvitation invite) {
        if (invite.isRevoked() || invite.getAcceptedBy() != null || !invite.getExpiresAt().isAfter(Instant.now())) {
            throw invalidInvite();
        }
    }

    private AccessException invalidInvite() {
        return new AccessException(410, "邀请已失效，请联系账本创建者重新邀请");
    }

    void lockBook(Long bookId) {
        bookRepository.lockById(bookId).orElseThrow(() -> new AccessException(404, "账本不存在或无权访问"));
    }
}
