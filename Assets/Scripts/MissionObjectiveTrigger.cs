using UnityEngine;
using RoyalRage;
public class MissionObjectiveTrigger:MonoBehaviour
{
    [SerializeField] private StoryMissionManager missionManager;
    [SerializeField] private bool completeOnEnter=true;
    [SerializeField] private string playerTag="Player";
    private bool activated;
    public void Configure(StoryMissionManager manager) => missionManager = manager;
    private void OnTriggerEnter(Collider other)
    {
        if(activated||!completeOnEnter||!other.CompareTag(playerTag))return;
        activated=true;
        missionManager?.CompleteCurrentMission();
        gameObject.SetActive(false);
    }
}