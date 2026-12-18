package dev.anvilcraft.rg.sdp;

import dev.anvilcraft.rg.api.RGValidator.BooleanValidator;
import dev.anvilcraft.rg.api.RGValidator.StringInSetValidator;
import dev.anvilcraft.rg.api.Rule;
import dev.anvilcraft.rg.api.server.RGServerRules;

import java.util.Set;

@RGServerRules(value = "silicone_dolls_plus", languages = {"zh_cn", "en_us"})
public class PlusRules {
    @Rule(allowed = {"true", "false"}, categories = {"silicone_dolls_plus"}, validator = {BooleanValidator.class})
    public static boolean fakePlayerDieKick = false;

    @Rule(allowed = {"owner", "all", "op"}, categories = {"silicone_dolls_plus"}, validator = {PossessValidator.class})
    public static String dollPossessPermission = "owner";

    public static class PossessValidator extends StringInSetValidator {
        @Override
        public Set<String> getSet() {
            return Set.of("owner", "all", "op");
        }
    }
}
