using UnityEngine;

namespace RoyalRage
{
    public static class RoyalRageSaveSystem
    {
        private const string LevelKey = "royal_rage_level";
        private const string MissionKey = "royal_rage_mission";

        public static void SaveProgress(int level, int mission)
        {
            PlayerPrefs.SetInt(LevelKey, Mathf.Clamp(level, 1, 10));
            PlayerPrefs.SetInt(MissionKey, Mathf.Max(0, mission));
            PlayerPrefs.Save();
        }

        public static int LoadLevel() => Mathf.Clamp(PlayerPrefs.GetInt(LevelKey, 1), 1, 10);
        public static int LoadMission() => Mathf.Max(0, PlayerPrefs.GetInt(MissionKey, 0));
        public static void ResetProgress()
        {
            PlayerPrefs.DeleteKey(LevelKey);
            PlayerPrefs.DeleteKey(MissionKey);
        }
    }
}