using System.Collections;
using UnityEngine;
namespace RoyalRage
{
    public class HeroSpeedAbility : MonoBehaviour
    {
        private ThirdPersonHeroController controller;
        private void Awake(){controller=GetComponent<ThirdPersonHeroController>();}
        public void Activate(float multiplier,float seconds)
        {if(controller)controller.StartCoroutine(SpeedRoutine(multiplier,seconds));}
        private IEnumerator SpeedRoutine(float multiplier,float seconds)
        {
            controller.SetSpeedMultiplier(multiplier);
            yield return new WaitForSeconds(seconds);
            if(controller)controller.SetSpeedMultiplier(1f);
        }
    }
}