package com.aa.dexrt.service.commissions;

import com.aa.dexrt.domain.DexCommissions;

public interface IDexCommissionsAdjuster {
    DexCommissions adjustDexCommissions(DexCommissions dexCommissions, String pairId);
}
