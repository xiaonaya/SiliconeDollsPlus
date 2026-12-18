package dev.anvilcraft.rg.sdp.client;


public final class ClientBodyState {
    private static String currentBody;
    private static boolean possessing;
    private static volatile boolean bodyDown;
    private static float health;
    private static float maxHealth;
    private static int food;
    private static String gameMode = "";
    private static String dimension = "";
    private static double x;
    private static double y;
    private static double z;

    private ClientBodyState() {
    }

    public static void set(String body, boolean possesses) {
        set(body, possesses, 0.0F, 0.0F, 0, "", "", 0.0, 0.0, 0.0);
    }

    public static void set(String body, boolean possesses,
                           float bodyHealth, float bodyMaxHealth, int bodyFood,
                           String bodyGameMode, String bodyDimension,
                           double bodyX, double bodyY, double bodyZ) {
        currentBody = body == null || body.isEmpty() ? null : body;
        boolean wasPossessing = possessing;
        possessing = possesses;
        health = bodyHealth;
        maxHealth = bodyMaxHealth;
        food = bodyFood;
        gameMode = bodyGameMode == null ? "" : bodyGameMode;
        dimension = bodyDimension == null ? "" : bodyDimension;
        x = bodyX;
        y = bodyY;
        z = bodyZ;
        // 退出附身或刚进入新的假人身体时，清掉上一具身体留下的“本体死亡”提示。
        if (!possesses || !wasPossessing) {
            bodyDown = false;
            if (!possesses) {
                health = 0.0F;
                maxHealth = 0.0F;
                food = 0;
                gameMode = "";
                dimension = "";
                x = 0.0;
                y = 0.0;
                z = 0.0;
            }
        }
    }

    public static void setBodyDown(boolean down) {
        bodyDown = down;
    }

    public static String get() {
        return currentBody;
    }

    public static boolean isPossessing() {
        return possessing;
    }

    public static boolean isBodyDown() {
        return bodyDown;
    }

    public static float health() {
        return health;
    }

    public static float maxHealth() {
        return maxHealth;
    }

    public static int food() {
        return food;
    }

    public static String gameMode() {
        return gameMode;
    }

    public static String dimension() {
        return dimension;
    }

    public static double x() {
        return x;
    }

    public static double y() {
        return y;
    }

    public static double z() {
        return z;
    }
}
