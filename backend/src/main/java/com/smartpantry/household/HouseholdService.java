package com.smartpantry.household;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smartpantry.common.ApiException;
import com.smartpantry.household.HouseholdDtos.CreateHouseholdRequest;
import com.smartpantry.household.HouseholdDtos.HouseholdDetail;
import com.smartpantry.household.HouseholdDtos.HouseholdSummary;
import com.smartpantry.household.HouseholdDtos.MemberView;
import com.smartpantry.household.HouseholdDtos.UpdateHouseholdRequest;
import com.smartpantry.user.User;
import com.smartpantry.user.UserRepository;

/**
 * Households replace the legacy "family" concept. Invariant: every user always has an active
 * household (a personal one is created on sign-up and whenever they would otherwise have none),
 * so no screen can dead-end with "you must be part of a family".
 */
@Service
@Transactional
public class HouseholdService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O/1/I
    private static final SecureRandom RANDOM = new SecureRandom();

    private final HouseholdRepository households;
    private final HouseholdMemberRepository members;
    private final UserRepository users;

    public HouseholdService(HouseholdRepository households, HouseholdMemberRepository members, UserRepository users) {
        this.households = households;
        this.members = members;
        this.users = users;
    }

    /** Resolved membership of the caller in their active household. */
    public record Membership(UUID userId, UUID householdId, HouseholdRole role, Household household) {
        public boolean isAdmin() {
            return role.isAdmin();
        }

        public boolean canDelete() {
            return role.isAdmin() || household.isMembersCanDelete();
        }
    }

    public Membership active(UUID userId) {
        User user = requireUser(userId);
        if (user.getActiveHouseholdId() != null) {
            var m = members.findByHouseholdIdAndUserId(user.getActiveHouseholdId(), userId);
            if (m.isPresent()) {
                return toMembership(m.get());
            }
        }
        return toMembership(ensureHousehold(user));
    }

    public HouseholdMember createPersonalHousehold(User user) {
        String base = user.getName().trim();
        String name = (base.length() > 48 ? base.substring(0, 48) : base) + "'s Household";
        return createWithOwner(user, name, null);
    }

    @Transactional(readOnly = true)
    public List<HouseholdSummary> list(UUID userId) {
        User user = requireUser(userId);
        return members.findByUserIdOrderByJoinedAtAsc(userId).stream()
                .map(m -> {
                    Household h = m.getHousehold() != null ? m.getHousehold() : requireHousehold(m.getHouseholdId());
                    return new HouseholdSummary(m.getHouseholdId(), h.getName(), h.getDescription(), m.getRole(),
                            members.countByHouseholdId(m.getHouseholdId()),
                            m.getHouseholdId().equals(user.getActiveHouseholdId()));
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public HouseholdDetail detail(UUID userId, UUID householdId) {
        HouseholdMember me = requireMember(householdId, userId);
        User user = requireUser(userId);
        Household h = requireHousehold(householdId);
        List<HouseholdMember> all = members.findByHouseholdIdOrderByJoinedAtAsc(householdId);
        // load users explicitly: members saved earlier in this transaction have no initialised association
        Map<UUID, User> byId = users.findAllById(all.stream().map(HouseholdMember::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        List<MemberView> list = all.stream()
                .filter(m -> byId.containsKey(m.getUserId()))
                .map(m -> {
                    User u = byId.get(m.getUserId());
                    return new MemberView(m.getUserId(), u.getName(), u.getEmail(), m.getRole(), m.getJoinedAt());
                })
                .toList();
        return new HouseholdDetail(h.getId(), h.getName(), h.getDescription(), me.getRole(),
                me.getRole().isAdmin() ? h.getInviteCode() : null, h.isMembersCanDelete(),
                householdId.equals(user.getActiveHouseholdId()), h.getCreatedAt(), list);
    }

    public HouseholdDetail create(UUID userId, CreateHouseholdRequest req) {
        User user = requireUser(userId);
        HouseholdMember owner = createWithOwner(user, req.name().trim(), blankToNull(req.description()));
        return detail(userId, owner.getHouseholdId());
    }

    public HouseholdDetail join(UUID userId, String rawCode) {
        User user = requireUser(userId);
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        Household h = households.findByInviteCode(code)
                .orElseThrow(() -> ApiException.notFound("No household with that invite code was"));
        if (members.findByHouseholdIdAndUserId(h.getId(), userId).isPresent()) {
            throw ApiException.conflict("You are already a member of " + h.getName());
        }
        members.save(new HouseholdMember(h.getId(), userId, HouseholdRole.MEMBER));
        user.setActiveHouseholdId(h.getId());
        return detail(userId, h.getId());
    }

    public void activate(UUID userId, UUID householdId) {
        requireMember(householdId, userId);
        requireUser(userId).setActiveHouseholdId(householdId);
    }

    public HouseholdDetail update(UUID userId, UUID householdId, UpdateHouseholdRequest req) {
        requireAdmin(householdId, userId);
        Household h = requireHousehold(householdId);
        if (req.name() != null) {
            h.setName(req.name().trim());
        }
        if (req.description() != null) {
            h.setDescription(blankToNull(req.description()));
        }
        if (req.membersCanDelete() != null) {
            h.setMembersCanDelete(req.membersCanDelete());
        }
        return detail(userId, householdId);
    }

    public String regenerateInviteCode(UUID userId, UUID householdId) {
        requireAdmin(householdId, userId);
        Household h = requireHousehold(householdId);
        h.setInviteCode(newInviteCode());
        return h.getInviteCode();
    }

    public void changeRole(UUID userId, UUID householdId, UUID targetId, HouseholdRole role) {
        HouseholdMember actor = requireAdmin(householdId, userId);
        if (role == HouseholdRole.OWNER) {
            throw ApiException.badRequest("Use transfer-ownership to make someone the owner");
        }
        HouseholdMember target = members.findByHouseholdIdAndUserId(householdId, targetId)
                .orElseThrow(() -> ApiException.notFound("Member"));
        if (target.getRole() == HouseholdRole.OWNER) {
            throw ApiException.forbidden("The owner's role cannot be changed");
        }
        if (target.getRole() == HouseholdRole.ADMIN && actor.getRole() != HouseholdRole.OWNER
                && !targetId.equals(userId)) {
            throw ApiException.forbidden("Only the owner can change another admin's role");
        }
        target.setRole(role);
    }

    public void transferOwnership(UUID userId, UUID householdId, UUID targetId) {
        HouseholdMember actor = requireMember(householdId, userId);
        if (actor.getRole() != HouseholdRole.OWNER) {
            throw ApiException.forbidden("Only the owner can transfer ownership");
        }
        if (targetId.equals(userId)) {
            throw ApiException.badRequest("You already own this household");
        }
        HouseholdMember target = members.findByHouseholdIdAndUserId(householdId, targetId)
                .orElseThrow(() -> ApiException.notFound("Member"));
        target.setRole(HouseholdRole.OWNER);
        actor.setRole(HouseholdRole.ADMIN);
    }

    public void removeMember(UUID userId, UUID householdId, UUID targetId) {
        HouseholdMember actor = requireAdmin(householdId, userId);
        if (targetId.equals(userId)) {
            throw ApiException.badRequest("Use 'leave' to remove yourself");
        }
        HouseholdMember target = members.findByHouseholdIdAndUserId(householdId, targetId)
                .orElseThrow(() -> ApiException.notFound("Member"));
        if (target.getRole() == HouseholdRole.OWNER) {
            throw ApiException.forbidden("The owner cannot be removed");
        }
        if (target.getRole() == HouseholdRole.ADMIN && actor.getRole() != HouseholdRole.OWNER) {
            throw ApiException.forbidden("Only the owner can remove an admin");
        }
        members.delete(target);
        members.flush();
        User removed = requireUser(targetId);
        if (householdId.equals(removed.getActiveHouseholdId())) {
            removed.setActiveHouseholdId(null);
            ensureHousehold(removed);
        }
    }

    public void leave(UUID userId, UUID householdId) {
        HouseholdMember me = requireMember(householdId, userId);
        long count = members.countByHouseholdId(householdId);
        if (me.getRole() == HouseholdRole.OWNER) {
            if (count > 1) {
                throw ApiException.conflict("Transfer ownership to another member before leaving");
            }
            delete(userId, householdId); // sole member: leaving == deleting
            return;
        }
        members.delete(me);
        members.flush();
        User user = requireUser(userId);
        if (householdId.equals(user.getActiveHouseholdId())) {
            user.setActiveHouseholdId(null);
            ensureHousehold(user);
        }
    }

    /** Deletes the household and (via FK cascades) all of its pantry, shopping and waste data. */
    public void delete(UUID userId, UUID householdId) {
        HouseholdMember me = requireMember(householdId, userId);
        if (me.getRole() != HouseholdRole.OWNER) {
            throw ApiException.forbidden("Only the owner can delete the household");
        }
        List<UUID> memberIds = members.findUserIds(householdId);
        households.deleteHousehold(householdId); // bulk delete, clears persistence context
        for (UUID memberId : memberIds) {
            users.findById(memberId).ifPresent(u -> {
                if (u.getActiveHouseholdId() == null || householdId.equals(u.getActiveHouseholdId())) {
                    u.setActiveHouseholdId(null);
                    ensureHousehold(u);
                }
            });
        }
    }

    // ----------------------------------------------------------------------------------------

    private HouseholdMember ensureHousehold(User user) {
        List<HouseholdMember> mine = members.findByUserIdOrderByJoinedAtAsc(user.getId());
        if (!mine.isEmpty()) {
            user.setActiveHouseholdId(mine.getFirst().getHouseholdId());
            return mine.getFirst();
        }
        return createPersonalHousehold(user);
    }

    private HouseholdMember createWithOwner(User user, String name, String description) {
        Household h = households.save(new Household(name, description, newInviteCode()));
        HouseholdMember owner = members.save(new HouseholdMember(h.getId(), user.getId(), HouseholdRole.OWNER));
        user.setActiveHouseholdId(h.getId());
        users.save(user);
        return owner;
    }

    private Membership toMembership(HouseholdMember m) {
        Household h = m.getHousehold() != null ? m.getHousehold() : requireHousehold(m.getHouseholdId());
        return new Membership(m.getUserId(), m.getHouseholdId(), m.getRole(), h);
    }

    private HouseholdMember requireMember(UUID householdId, UUID userId) {
        // 404 rather than 403 so non-members cannot probe which household ids exist
        return members.findByHouseholdIdAndUserId(householdId, userId)
                .orElseThrow(() -> ApiException.notFound("Household"));
    }

    private HouseholdMember requireAdmin(UUID householdId, UUID userId) {
        HouseholdMember m = requireMember(householdId, userId);
        if (!m.getRole().isAdmin()) {
            throw ApiException.forbidden("Only the owner or an admin can do that");
        }
        return m;
    }

    private Household requireHousehold(UUID id) {
        return households.findById(id).orElseThrow(() -> ApiException.notFound("Household"));
    }

    private User requireUser(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.unauthorized("Account no longer exists"));
    }

    private String newInviteCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 8; i++) {
                sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            if (!households.existsByInviteCode(sb.toString())) {
                return sb.toString();
            }
        }
        throw new IllegalStateException("Could not generate a unique invite code");
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
