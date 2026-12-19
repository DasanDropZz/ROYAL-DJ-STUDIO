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
        public int CompletionSerial { get; private set; }
        public string LastCompletedMissionTitle { get; private set; }

        public Mission CurrentMission =>
            missions != null && CurrentMissionIndex >= 0 && CurrentMissionIndex < missions.Length
                ? missions[CurrentMissionIndex] : null;

        public void Configure(Mission[] missionList, PowerUnlockProgression powerProgression)
        {
            missions = missionList;
            progression = powerProgression;
            if (missions == null || missions.Length == 0)
            {
                CurrentMissionIndex = -1;
                return;
            }

            int savedProgress = RoyalRageSaveSystem.LoadMission();
            CurrentMissionIndex = savedProgress > missions.Length
                ? missions.Length
                : Mathf.Clamp(savedProgress - 1, -1, missions.Length - 1);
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
            DefeatedTrackedEnemies = Mathf.Min(DefeatedTrackedEnemies + 1, RequiredEnemyDefeats);
            TryCompleteDefeatMission();
        }

        private void TryCompleteDefeatMission()
        {
            if (CurrentMissionIndex == 1 && RequiredEnemyDefeats > 0 &&
                DefeatedTrackedEnemies >= RequiredEnemyDefeats)
                CompleteCurrentMission();
        }

        public void BeginOrResumeMission()
        {
            if (CurrentMissionIndex < 0)
            {
                StartNextMission();
                return;
            }
            if (CurrentMission != null)
            {
                onMissionStarted?.Invoke(CurrentMissionIndex);
                TryCompleteDefeatMission();
            }
        }

        public void StartNextMission()
        {
            if (missions == null) return;
            int next = CurrentMissionIndex + 1;
            if (next >= missions.Length)
            {
                CurrentMissionIndex = missions.Length;
                SaveMissionProgress(missions.Length + 1);
                return;
            }

            CurrentMissionIndex = next;
            SaveMissionProgress(CurrentMissionIndex + 1);
            onMissionStarted?.Invoke(next);
            TryCompleteDefeatMission();
        }

        public void CompleteCurrentMission()
        {
            Mission completed = CurrentMission;
            if (completed == null) return;

            int completedIndex = CurrentMissionIndex;
            LastCompletedMissionTitle = completed.title;
            CompletionSerial++;

            if (progression != null)
            {
                int nextPower = Mathf.Max(progression.CurrentLevel + 1, completed.unlockPowerLevel);
                progression.SetLevel(nextPower);
            }

            onMissionCompleted?.Invoke(completedIndex);
            StartNextMission();
        }

        private void SaveMissionProgress(int savedMissionCount)
        {
            RoyalRageSaveSystem.SaveProgress(RoyalRageSaveSystem.LoadLevel(), savedMissionCount);
        }
    }
}