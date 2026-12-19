using UnityEngine;
using UnityEngine.Events;

[System.Serializable]
public class PowerUnlockedEvent : UnityEvent<int, string> { }

public class PowerUnlockProgression : MonoBehaviour
{
    public int currentLevel = 1;
    public PowerUnlockedEvent onPowerUnlocked;
    readonly string[] powers = {
        "Super Punch", "Fire Blast", "Lightning Strike", "Super Jump",
        "Flight", "Laser Eyes", "Energy Blast", "Super Speed",
        "Teleportation", "Ultimate Rage"
    };

    public string CurrentPower => powers[Mathf.Clamp(currentLevel - 1, 0, powers.Length - 1)];

    public void SetLevel(int level)
    {
        int next = Mathf.Clamp(level, 1, powers.Length);
        if (next <= currentLevel) return;
        currentLevel = next;
        onPowerUnlocked?.Invoke(currentLevel, CurrentPower);
    }

    public void CompleteMainMission()
    {
        if (currentLevel < powers.Length) SetLevel(currentLevel + 1);
    }

    public bool IsUnlocked(int level) => level >= 1 && level <= currentLevel;
}
