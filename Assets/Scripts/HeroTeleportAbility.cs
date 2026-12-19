using UnityEngine;
namespace RoyalRage
{
    public class HeroTeleportAbility : MonoBehaviour
    {
        public void TeleportForward(float distance)
        {
            Vector3 destination=transform.position+transform.forward*distance;
            if(Physics.Raycast(destination+Vector3.up*5f,Vector3.down,out RaycastHit hit,12f))destination.y=hit.point.y;
            CharacterController cc=GetComponent<CharacterController>();
            if(cc)cc.enabled=false;
            transform.position=destination;
            if(cc)cc.enabled=true;
        }
    }
}