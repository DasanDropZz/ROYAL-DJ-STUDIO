using UnityEngine;
using UnityEngine.Events;

namespace RoyalRage
{
    public class StoryMissionManager : MonoBehaviour
    {
        [System.Serializable] public class Mission
        {
            public string title;
            [TextArea] public string objective;
            public int unlockPowerLevel = 1;
        }

        [SerializeField] private Mission[] missions;
        [SerializeField] private PowerUnlockProgression progression;
        [SerializeField] private UnityEvent<int> onMissionStarted;
        [SerializeField] private UnityEvent<int> onMissionCompleted;
        public int CurrentMissionIndex { get; private set; } = -1;

        public void Configure(Mission[] missionList, PowerUnlockProgression powerProgression)
        {
            missions = missionList;
            progression = powerProgression;
        }
        public Mission CurrentMission => CurrentMissionIndex >= 0 && CurrentMissionIndex < missions.Length ? missions[CurrentMissionIndex] : null;

        public void StartNextMission()
        {
            int next = CurrentMissionIndex + 1;
            if (missions == null || next >= missions.Length) return;
            CurrentMissionIndex = next;
            onMissionStarted?.Invoke(next);
        }

        public void CompleteCurrentMission()
        {
            if (CurrentMission == null) return;
            progression?.CompleteMainMission();
            onMissionCompleted?.Invoke(CurrentMissionIndex);
            StartNextMission();
        }
    }
}