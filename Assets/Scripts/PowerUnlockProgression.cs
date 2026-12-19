using UnityEngine;
using UnityEngine.Events;
[System.Serializable] public class PowerUnlockedEvent:UnityEvent<int,string>{}
public class PowerUnlockProgression:MonoBehaviour
{
    public int currentLevel=1;
    public PowerUnlockedEvent onPowerUnlocked;
    private readonly string[] powers={"Super Punch","Fire Blast","Lightning Strike","Super Jump","Flight","Laser Eyes","Energy Blast","Super Speed","Teleportation","Ultimate Rage"};
    public int CurrentLevel=>Mathf.Clamp(currentLevel,1,powers.Length);
    public string CurrentPower=>powers[CurrentLevel-1];
    private void Start(){currentLevel=RoyalRage.RoyalRageSaveSystem.LoadLevel();}
    public void SetLevel(int level)
    {
        int next=Mathf.Clamp(level,1,powers.Length);if(next<=currentLevel)return;
        currentLevel=next;onPowerUnlocked?.Invoke(currentLevel,CurrentPower);
        RoyalRage.RoyalRageSaveSystem.SaveProgress(currentLevel,RoyalRage.RoyalRageSaveSystem.LoadMission());
    }
    public void CompleteMainMission(){if(currentLevel<powers.Length)SetLevel(currentLevel+1);}
    public bool IsUnlocked(int level)=>level>=1&&level<=currentLevel;
}