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
        public int DefeatedTrackedEnemies { get; private set; }
        public int RequiredEnemyDefeats { get; private set; }

        public Mission CurrentMission =>
            missions != null && CurrentMissionIndex >= 0 && CurrentMissionIndex < missions.Length
                ? missions[CurrentMissionIndex] : null;

        public void Configure(Mission[] missionList, PowerUnlockProgression powerProgression)
        {
            missions = missionList;
            progression = powerProgression;
        }

        public void ConfigureEnemyDefeatObjective(int requiredDefeats)
        {
            RequiredEnemyDefeats = Mathf.Max(0, requiredDefeats);
            TryCompleteDefeatMission();
        }

        public void TrackEnemy(EnemyHealth enemy)
        {
            if (enemy == null) return;
            enemy.onDefeated.AddListener(HandleTrackedEnemyDefeated);
            if (enemy.IsDefeated) DefeatedTrackedEnemies++;
        }

        private void HandleTrackedEnemyDefeated()
        {
            DefeatedTrackedEnemies++;
            TryCompleteDefeatMission();
        }

        private void TryCompleteDefeatMission()
        {
            // Mission 2 (index 1) is the gang-clear mission.
            if (CurrentMissionIndex == 1 && RequiredEnemyDefeats > 0 &&
                DefeatedTrackedEnemies >= RequiredEnemyDefeats)
                CompleteCurrentMission();
        }

        public void StartNextMission()
        {
            int next = CurrentMissionIndex + 1;
            if (missions == null || next >= missions.Length) return;
            CurrentMissionIndex = next;
            onMissionStarted?.Invoke(next);
            TryCompleteDefeatMission();
        }

        public void CompleteCurrentMission()
        {
            if (CurrentMission == null) return;
            int completedIndex = CurrentMissionIndex;
            progression?.CompleteMainMission();
            onMissionCompleted?.Invoke(completedIndex);
            StartNextMission();
        }
    }
}