using UnityEngine;
using RoyalRage;

public class MissionObjectiveTrigger : MonoBehaviour
{
    [SerializeField] private StoryMissionManager missionManager;
    [SerializeField] private int missionIndex;
    [SerializeField] private bool completeOnEnter = true;
    [SerializeField] private string playerTag = "Player";
    private bool activated;

    public void Configure(StoryMissionManager manager, int index)
    {
        missionManager = manager;
        missionIndex = index;
    }

    private void OnTriggerEnter(Collider other)
    {
        if (activated || !completeOnEnter || missionManager == null ||
            missionManager.CurrentMissionIndex != missionIndex ||
            !other.CompareTag(playerTag)) return;

        activated = true;
        missionManager.CompleteCurrentMission();
        gameObject.SetActive(false);
    }
}