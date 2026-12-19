using UnityEngine;
using UnityEngine.EventSystems;

namespace RoyalRage
{
    // Connect the UI joystick's normalized Vector2 and action buttons to these public methods.
    public class MobileGameControls : MonoBehaviour
    {
        [SerializeField] private ThirdPersonHeroController hero;
        [SerializeField] private PowerAbilityController powers;
        [SerializeField] private HeroJumpAbility jumpAbility;
        private Vector2 moveInput;

        public void SetMoveX(float value) => moveInput.x = Mathf.Clamp(value, -1f, 1f);
        public void SetMoveY(float value) => moveInput.y = Mathf.Clamp(value, -1f, 1f);
        public void SetMove(Vector2 value) => moveInput = Vector2.ClampMagnitude(value, 1f);
        public void StopMove() => moveInput = Vector2.zero;
        public void Attack() => hero?.SendMessage("MobileAttack", SendMessageOptions.DontRequireReceiver);
        public void UsePower() => powers?.TryUseCurrentPower();
        public void Jump() => jumpAbility?.TryJump();

        private void Update()
        {
            if (hero) hero.SetMobileInput(moveInput);
        }
    }
}