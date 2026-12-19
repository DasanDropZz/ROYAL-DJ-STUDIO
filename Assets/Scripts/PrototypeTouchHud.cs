using UnityEngine;

// Temporary functional touch HUD for the greybox build. Replace with polished Canvas UI later.
public class PrototypeTouchHud:MonoBehaviour
{
    [SerializeField] private ThirdPersonHeroController hero;
    [SerializeField] private HeroCombatController combat;
    [SerializeField] private RoyalRage.PowerAbilityController powers;
    [SerializeField] private RoyalRage.HeroJumpAbility jump;
    [SerializeField] private HeroDodgeAbility dodge;
    private GUIStyle buttonStyle;
    private RoyalRage.StoryMissionManager missionManager;
    private HeroHealth heroHealth;
    private EnemyHealth bossHealth;
    private void Awake()
    {
        if(!hero)hero=FindObjectOfType<ThirdPersonHeroController>();
        if(!combat)combat=FindObjectOfType<HeroCombatController>();
        if(!powers)powers=FindObjectOfType<RoyalRage.PowerAbilityController>();
        if(!jump)jump=FindObjectOfType<RoyalRage.HeroJumpAbility>();
        if(!dodge)dodge=FindObjectOfType<HeroDodgeAbility>();
        missionManager=FindObjectOfType<RoyalRage.StoryMissionManager>();
        heroHealth=FindObjectOfType<HeroHealth>();
        GameObject boss=GameObject.Find("ROYAL_RAGE_BOSS");
        if(boss)bossHealth=boss.GetComponent<EnemyHealth>();
    }
    private void OnGUI()
    {
        if(!hero)return;
        if(buttonStyle==null)
        {
            buttonStyle=new GUIStyle(GUI.skin.button);
            buttonStyle.fontSize=Mathf.Max(18,Screen.width/42);
            buttonStyle.fontStyle=FontStyle.Bold;
        }
        if(missionManager&&missionManager.CurrentMission!=null)
        {
            GUI.Label(new Rect(16,12,Screen.width-32,54),missionManager.CurrentMission.title+" — "+missionManager.CurrentMission.objective,buttonStyle);
        }
        if(heroHealth)GUI.Label(new Rect(16,64,Screen.width*.42f,32),"HERO HP: "+Mathf.CeilToInt(heroHealth.CurrentHealth),buttonStyle);
        if(bossHealth)GUI.Label(new Rect(Screen.width*.52f,64,Screen.width*.45f,32),"BOSS HP: "+Mathf.CeilToInt(bossHealth.CurrentHealth),buttonStyle);
        if(combat)GUI.Label(new Rect(16,98,Screen.width*.4f,30),"COMBO x"+combat.ComboStep,buttonStyle);
        float s=Mathf.Clamp(Screen.width*.105f,64f,108f);
        float pad=18f;
        Vector2 move=Vector2.zero;
        Rect up=new Rect(pad+s,pad+s*.15f,s,s*.8f);
        Rect left=new Rect(pad,pad+s,s,s*.8f);
        Rect down=new Rect(pad+s,pad+s,s,s*.8f);
        Rect right=new Rect(pad+s*2,pad+s,s,s*.8f);
        if(GUI.RepeatButton(up,"▲",buttonStyle))move.y=1;
        if(GUI.RepeatButton(down,"▼",buttonStyle))move.y=-1;
        if(GUI.RepeatButton(left,"◀",buttonStyle))move.x=-1;
        if(GUI.RepeatButton(right,"▶",buttonStyle))move.x=1;
        hero.SetMobileInput(move);

        float actionX=Screen.width-pad-s;
        float baseY=Screen.height-pad-s;
        if(GUI.Button(new Rect(actionX,baseY,s,s),"PUNCH",buttonStyle))combat?.Attack();
        if(GUI.Button(new Rect(actionX-s*1.1f,baseY-s*.9f,s,s),"POWER",buttonStyle))powers?.TryUseCurrentPower();
        if(GUI.Button(new Rect(actionX-s*1.1f,baseY,s,s),"DODGE",buttonStyle))dodge?.TryDodge();
        if(GUI.Button(new Rect(actionX,baseY-s*1.1f,s,s),"JUMP",buttonStyle))jump?.TryJump();
    }
}