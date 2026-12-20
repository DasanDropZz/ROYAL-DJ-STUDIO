using UnityEngine;

// Temporary functional touch HUD for the greybox build. Replace with polished Canvas UI later.
public class PrototypeTouchHud : MonoBehaviour
{
    [SerializeField] private ThirdPersonHeroController hero;
    [SerializeField] private HeroCombatController combat;
    [SerializeField] private RoyalRage.PowerAbilityController powers;
    [SerializeField] private RoyalRage.HeroJumpAbility jump;
    [SerializeField] private HeroDodgeAbility dodge;

    private GUIStyle buttonStyle;
    private GUIStyle labelStyle;
    private GUIStyle bannerStyle;
    private int lastCompletionSerial;
    private float completionBannerUntil;
    private string completionBannerText;
    private RoyalRage.StoryMissionManager missionManager;
    private HeroHealth heroHealth;
    private EnemyHealth bossHealth;
    private bool bossDefeated;
    private bool paused;

    private void Awake()
    {
        if (!hero) hero = FindObjectOfType<ThirdPersonHeroController>();
        if (!combat) combat = FindObjectOfType<HeroCombatController>();
        if (!powers) powers = FindObjectOfType<RoyalRage.PowerAbilityController>();
        if (!jump) jump = FindObjectOfType<RoyalRage.HeroJumpAbility>();
        if (!dodge) dodge = FindObjectOfType<HeroDodgeAbility>();
        missionManager = FindObjectOfType<RoyalRage.StoryMissionManager>();
        if (missionManager) lastCompletionSerial = missionManager.CompletionSerial;
        heroHealth = FindObjectOfType<HeroHealth>();

        GameObject boss = GameObject.Find("ROYAL_RAGE_BOSS");
        if (boss)
        {
            bossHealth = boss.GetComponent<EnemyHealth>();
            if (bossHealth)
            {
                bossHealth.onDefeated.AddListener(() => bossDefeated = true);
                bossDefeated = bossHealth.IsDefeated;
            }
        }
    }

    private void Update()
    {
        if (!missionManager || missionManager.CompletionSerial == lastCompletionSerial) return;
        lastCompletionSerial = missionManager.CompletionSerial;
        completionBannerText = "MISSION COMPLETE!\n" + missionManager.LastCompletedMissionTitle + "\nPOWER UPGRADED";
        completionBannerUntil = Time.unscaledTime + 3.2f;
    }

    private void OnGUI()
    {
        if (!hero) return;
        EnsureStyles();

        if (paused)
        {
            float panelW = Mathf.Min(Screen.width * .72f, 440f);
            float panelH = 220f;
            float panelX = (Screen.width - panelW) * .5f;
            float panelY = (Screen.height - panelH) * .5f;
            GUI.Box(new Rect(panelX, panelY, panelW, panelH), GUIContent.none);
            GUIStyle pauseTitle = new GUIStyle(labelStyle)
            {
                alignment = TextAnchor.MiddleCenter,
                fontSize = Mathf.Max(26, Screen.width / 24)
            };
            GUI.Label(new Rect(panelX + 12, panelY + 20, panelW - 24, 54), "GAME PAUSED", pauseTitle);
            if (GUI.Button(new Rect(panelX + panelW * .18f, panelY + 100, panelW * .64f, 58), "RESUME", buttonStyle))
                ResumeGame();
            return;
        }

        float pauseW = Mathf.Clamp(Screen.width * .12f, 76f, 112f);
        if (GUI.Button(new Rect(Screen.width - pauseW - 16f, 16f, pauseW, 48f), "Ⅱ  PAUSE", buttonStyle))
            PauseGame();

        if (missionManager && missionManager.CurrentMission != null)
        {
            var mission = missionManager.CurrentMission;
            GUI.Label(new Rect(16, 12, Screen.width - 32, 48),
                mission.title + " — " + mission.objective, labelStyle);
            if (missionManager.CurrentMissionIndex == 1)
                GUI.Label(new Rect(16, 58, Screen.width - 32, 28),
                    "GANG DEFEATED: " + missionManager.DefeatedTrackedEnemies + " / " +
                    missionManager.RequiredEnemyDefeats, labelStyle);
        }

        DrawHealthBar(16, 92, Mathf.Min(Screen.width * .40f, 300f),
            heroHealth ? heroHealth.CurrentHealth : 0f,
            heroHealth ? heroHealth.MaxHealth : 1f, "HERO");

        if (bossHealth && !bossDefeated)
            DrawHealthBar(Screen.width * .52f, 92, Mathf.Min(Screen.width * .44f, 320f),
                bossHealth.CurrentHealth, bossHealth.maxHealth, "BOSS");
        else if (bossDefeated)
            GUI.Label(new Rect(Screen.width * .52f, 92, Screen.width * .44f, 34),
                "BOSS DEFEATED!", labelStyle);

        if (combat)
            GUI.Label(new Rect(16, 128, 220, 28), "COMBO x" + combat.ComboStep, labelStyle);

        if (missionManager && missionManager.CurrentMission == null && missionManager.CurrentMissionIndex >= 0)
            GUI.Label(new Rect(16, 12, Screen.width - 32, 42), "ALL MISSIONS COMPLETE!", labelStyle);

        if (Time.unscaledTime < completionBannerUntil)
        {
            if (bannerStyle == null) bannerStyle = new GUIStyle(GUI.skin.label) { alignment = TextAnchor.MiddleCenter, fontSize = Mathf.Max(22, Screen.width / 28), fontStyle = FontStyle.Bold, normal = { textColor = new Color(1f, .82f, .25f) }, wordWrap = true };
            float w = Mathf.Min(Screen.width * .72f, 560f), h = 112f;
            float x = (Screen.width - w) * .5f, y = (Screen.height - h) * .34f;
            GUI.Box(new Rect(x, y, w, h), GUIContent.none);
            GUI.Label(new Rect(x + 12, y + 10, w - 24, h - 20), completionBannerText, bannerStyle);
        }

        float s = Mathf.Clamp(Screen.width * .105f, 64f, 108f);
        float pad = 18f;
        Vector2 move = Vector2.zero;
        Rect up = new Rect(pad + s, pad + s * .15f, s, s * .8f);
        Rect left = new Rect(pad, pad + s, s, s * .8f);
        Rect down = new Rect(pad + s, pad + s, s, s * .8f);
        Rect right = new Rect(pad + s * 2, pad + s, s, s * .8f);
        if (GUI.RepeatButton(up, "▲", buttonStyle)) move.y = 1;
        if (GUI.RepeatButton(down, "▼", buttonStyle)) move.y = -1;
        if (GUI.RepeatButton(left, "◀", buttonStyle)) move.x = -1;
        if (GUI.RepeatButton(right, "▶", buttonStyle)) move.x = 1;
        hero.SetMobileInput(move);

        float actionX = Screen.width - pad - s;
        float baseY = Screen.height - pad - s;
        if (GUI.Button(new Rect(actionX, baseY, s, s), "PUNCH", buttonStyle)) combat?.Attack();
        if (GUI.Button(new Rect(actionX - s * 1.1f, baseY - s * .9f, s, s), "POWER", buttonStyle)) powers?.TryUseCurrentPower();
        if (GUI.Button(new Rect(actionX - s * 1.1f, baseY, s, s), "DODGE", buttonStyle)) dodge?.TryDodge();
        if (GUI.Button(new Rect(actionX, baseY - s * 1.1f, s, s), "JUMP", buttonStyle)) jump?.TryJump();
    }

    private void PauseGame()
    {
        if (paused) return;
        paused = true;
        Time.timeScale = 0f;
    }

    private void ResumeGame()
    {
        paused = false;
        Time.timeScale = 1f;
    }

    private void OnDestroy()
    {
        // Never leave the rest of the app frozen if this HUD is unloaded.
        Time.timeScale = 1f;
    }

    private void EnsureStyles()
    {
        if (buttonStyle == null)
            buttonStyle = new GUIStyle(GUI.skin.button)
            {
                fontSize = Mathf.Max(18, Screen.width / 42),
                fontStyle = FontStyle.Bold
            };
        if (labelStyle == null)
            labelStyle = new GUIStyle(GUI.skin.label)
            {
                fontSize = Mathf.Max(15, Screen.width / 55),
                fontStyle = FontStyle.Bold,
                normal = { textColor = Color.white },
                wordWrap = true
            };
    }

    private void DrawHealthBar(float x, float y, float width, float current, float maximum, string title)
    {
        float ratio = maximum <= 0f ? 0f : Mathf.Clamp01(current / maximum);
        GUI.Box(new Rect(x, y, width, 22), GUIContent.none);
        GUI.Box(new Rect(x + 2, y + 2, (width - 4) * ratio, 18), GUIContent.none);
        GUI.Label(new Rect(x, y + 23, width, 24),
            title + " HP " + Mathf.CeilToInt(current) + " / " + Mathf.CeilToInt(maximum), labelStyle);
    }
}