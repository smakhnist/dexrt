package com.aa.dexrt.service.commissions;

import com.aa.dexrt.domain.DexCommissions;

public class DefaultDexCommissionsAdjuster implements IDexCommissionsAdjuster {
    @Override
    public DexCommissions adjustDexCommissions(DexCommissions dexCommissions, String pairId) {
        return dexCommissions;
    }
}
