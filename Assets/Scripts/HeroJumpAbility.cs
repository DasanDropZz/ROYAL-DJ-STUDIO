using UnityEngine;
namespace RoyalRage
{
    public class HeroJumpAbility : MonoBehaviour
    {
        [SerializeField] private float boostedJump=12f;
        private ThirdPersonHeroController controller;
        private void Awake(){controller=GetComponent<ThirdPersonHeroController>();}
        public void TryJump()=>controller?.RequestJump(boostedJump);
        public void BoostJump()=>TryJump();
    }
}