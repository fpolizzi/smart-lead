package com.fpolizzi.smartlead.entity.enums;

import java.util.EnumSet;
import java.util.Set;

import static com.fpolizzi.smartlead.entity.enums.LeadType.DEMO_REQUEST;
import static com.fpolizzi.smartlead.entity.enums.LeadType.PARTNERSHIP;
import static com.fpolizzi.smartlead.entity.enums.LeadType.PRICING_INQUIRY;
import static com.fpolizzi.smartlead.entity.enums.LeadType.SUPPORT;

/**
 * Subcategory of a lead. Each value belongs to particular lead types.
 *
 * Created by fpolizzi on 10/25/26
 */
public enum Category {
    ENTERPRISE(DEMO_REQUEST),
    TECHNICAL_EVALUATION(DEMO_REQUEST),
    NEW_QUOTE(PRICING_INQUIRY),
    UPGRADE(PRICING_INQUIRY),
    CONTRACT(PRICING_INQUIRY),
    INTEGRATION(PARTNERSHIP),
    RESELLER(PARTNERSHIP),
    CO_MARKETING(PARTNERSHIP),
    BUG(SUPPORT),
    FAILURE(SUPPORT),
    BILLING(SUPPORT),
    ACCOUNT(SUPPORT),
    COMPLIANCE(LeadType.OTHER),
    GENERAL(DEMO_REQUEST, LeadType.OTHER),
    OTHER(LeadType.values());

    private final Set<LeadType> leadTypes;

    Category(LeadType first, LeadType... more) {
        this.leadTypes = EnumSet.of(first, more);
    }

    Category(LeadType[] all) {
        this.leadTypes = EnumSet.copyOf(java.util.List.of(all));
    }

    public boolean appliesTo(LeadType leadType) {
        return leadTypes.contains(leadType);
    }
}
