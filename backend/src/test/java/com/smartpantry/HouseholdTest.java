package com.smartpantry;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;

class HouseholdTest extends ApiTestSupport {

    private String activeHousehold(Account a) throws Exception {
        return read(doGet(a, "/api/me"), "$.household.id");
    }

    private String inviteCode(Account owner) throws Exception {
        return read(doGet(owner, "/api/households/active"), "$.inviteCode");
    }

    @Test
    void joiningSharesTheInventoryAndInviteCodesAreAdminOnly() throws Exception {
        Account owner = register("Olive");
        Account member = register("Max");
        String hid = activeHousehold(owner);
        createItem(owner, "Butter", 1, "UNITS", today().plusDays(30));

        doPost(member, "/api/households/join", Map.of("inviteCode", inviteCode(owner).toLowerCase()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.inviteCode").value(nullValue()));
        doPost(member, "/api/households/join", Map.of("inviteCode", inviteCode(owner)))
                .andExpect(status().isConflict());
        doPost(member, "/api/households/join", Map.of("inviteCode", "NOPE1234")).andExpect(status().isNotFound());

        doGet(member, "/api/pantry").andExpect(jsonPath("$[0].name").value("Butter"));
        doGet(member, "/api/households").andExpect(jsonPath("$.length()").value(2));
        doPost(member, "/api/households/" + hid + "/invite-code", null).andExpect(status().isForbidden());

        String newCode = read(doPost(owner, "/api/households/" + hid + "/invite-code", null), "$.inviteCode");
        doGet(owner, "/api/households/" + hid).andExpect(jsonPath("$.inviteCode").value(newCode));
    }

    @Test
    void ownerCanRestrictDeletionToAdmins() throws Exception {
        Account owner = register("Ruth");
        Account member = register("Sid");
        String hid = activeHousehold(owner);
        doPost(member, "/api/households/join", Map.of("inviteCode", inviteCode(owner)));
        String item = createItem(owner, "Jam", 1, "UNITS", today().plusDays(30));

        doPatch(member, "/api/households/" + hid, Map.of("membersCanDelete", false)).andExpect(status().isForbidden());
        doPatch(owner, "/api/households/" + hid, Map.of("membersCanDelete", false)).andExpect(status().isOk());

        doDelete(member, "/api/pantry/" + item).andExpect(status().isForbidden());
        doPost(member, "/api/pantry/" + item + "/discard", Map.of("reason", "SPOILED")).andExpect(status().isForbidden());
        doPost(member, "/api/pantry/" + item + "/consume", Map.of("quantity", 0.5)).andExpect(status().isOk());

        doPatch(owner, "/api/households/" + hid + "/members/" + member.id(), Map.of("role", "ADMIN"))
                .andExpect(status().isNoContent());
        doDelete(member, "/api/pantry/" + item).andExpect(status().isNoContent());
    }

    @Test
    void ownershipRulesLeaveRemoveAndTransfer() throws Exception {
        Account owner = register("Owen");
        Account member = register("Mia");
        String hid = activeHousehold(owner);
        doPost(member, "/api/households/join", Map.of("inviteCode", inviteCode(owner)));

        doPost(owner, "/api/households/" + hid + "/leave", null).andExpect(status().isConflict());
        doPatch(owner, "/api/households/" + hid + "/members/" + owner.id(), Map.of("role", "OWNER"))
                .andExpect(status().isBadRequest());
        doDelete(member, "/api/households/" + hid + "/members/" + owner.id()).andExpect(status().isForbidden());

        doPost(owner, "/api/households/" + hid + "/transfer-ownership", Map.of("userId", member.id().toString()))
                .andExpect(status().isNoContent());
        doGet(member, "/api/households/" + hid).andExpect(jsonPath("$.role").value("OWNER"));
        doPost(owner, "/api/households/" + hid + "/leave", null).andExpect(status().isNoContent());
        // after leaving, the ex-member falls back to another household they belong to
        doGet(owner, "/api/me").andExpect(jsonPath("$.household.id").value(org.hamcrest.Matchers.not(hid)));
        doGet(owner, "/api/households/" + hid).andExpect(status().isNotFound());
    }

    @Test
    void removedMembersAlwaysKeepAWorkingHousehold() throws Exception {
        Account owner = register("Ann");
        Account member = register("Ben");
        String hid = activeHousehold(owner);
        String bensOwn = activeHousehold(member);
        doPost(member, "/api/households/join", Map.of("inviteCode", inviteCode(owner)));
        doGet(member, "/api/me").andExpect(jsonPath("$.household.id").value(hid));

        doDelete(owner, "/api/households/" + hid + "/members/" + member.id()).andExpect(status().isNoContent());
        doGet(member, "/api/me").andExpect(jsonPath("$.household.id").value(bensOwn));
        doGet(member, "/api/pantry").andExpect(status().isOk());
    }

    @Test
    void deletingAHouseholdCascadesItsDataAndReassignsMembers() throws Exception {
        Account owner = register("Del");
        Account member = register("Dee");
        doPost(owner, "/api/households", Map.of("name", "Cabin")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true));
        String cabin = activeHousehold(owner);
        doPost(member, "/api/households/join", Map.of("inviteCode", inviteCode(owner)));
        String item = createItem(owner, "Beans", 1, "CAN", today().plusDays(100));
        doPost(owner, "/api/shopping", Map.of("name", "Milk"));
        doPost(owner, "/api/pantry/" + item + "/discard", Map.of("reason", "OTHER", "quantity", 0.5));

        doDelete(member, "/api/households/" + cabin).andExpect(status().isForbidden());
        doDelete(owner, "/api/households/" + cabin).andExpect(status().isNoContent());

        for (Account a : new Account[] { owner, member }) {
            doGet(a, "/api/me").andExpect(jsonPath("$.household.id").value(org.hamcrest.Matchers.not(cabin)));
            doGet(a, "/api/pantry").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
            doGet(a, "/api/shopping").andExpect(jsonPath("$.length()").value(0));
            doGet(a, "/api/waste").andExpect(jsonPath("$.length()").value(0));
        }
    }

    @Test
    void soleOwnerLeavingDeletesTheHouseholdAndGetsANewOne() throws Exception {
        Account solo = register("Solo");
        String hid = activeHousehold(solo);
        doPost(solo, "/api/households/" + hid + "/leave", null).andExpect(status().isNoContent());
        doGet(solo, "/api/me").andExpect(jsonPath("$.household.name").value("Solo's Household"))
                .andExpect(jsonPath("$.household.id").value(org.hamcrest.Matchers.not(hid)));
    }
}
