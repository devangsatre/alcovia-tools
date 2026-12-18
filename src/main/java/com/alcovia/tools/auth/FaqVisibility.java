package com.alcovia.tools.auth;

import com.alcovia.tools.model.Caller;
import com.alcovia.tools.model.FaqEntry;
import com.alcovia.tools.model.Role;

import java.util.List;
import java.util.Locale;

/**
 * The single place where FAQ audience rules are applied.
 *
 * <p>An FAQ entry is either for everyone ({@code audience: "all"}) or for staff only
 * ({@code audience: "internal"}). Only a coach is staff: parents and teens never see an entry
 * that is not marked for everyone. Any other or missing audience value is treated as internal,
 * so a new value added to the dataset can only narrow visibility, never widen it.</p>
 */
public final class FaqVisibility {

    private static final String AUDIENCE_ALL = "all";

    private FaqVisibility() {
    }

    /** True when the caller may be shown this FAQ entry. */
    public static boolean isVisibleTo(FaqEntry faq, Caller caller) {
        if (faq == null || caller == null || caller.role() == null) {
            return false;
        }
        if (isForEveryone(faq)) {
            return true;
        }
        return caller.role() == Role.COACH;
    }

    /** The entries of a list that the caller is allowed to see, in the original order. */
    public static List<FaqEntry> visibleOnly(List<FaqEntry> faqs, Caller caller) {
        return faqs.stream()
                .filter(faq -> isVisibleTo(faq, caller))
                .toList();
    }

    private static boolean isForEveryone(FaqEntry faq) {
        return faq.audience() != null && AUDIENCE_ALL.equals(faq.audience().trim().toLowerCase(Locale.ROOT));
    }
}
