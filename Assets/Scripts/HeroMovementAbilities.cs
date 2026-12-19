using System.Collections;
using UnityEngine;

namespace RoyalRage
{
    public class HeroJumpAbility : MonoBehaviour
    {
        [SerializeField] private float boostedJump = 12f;
        private ThirdPersonHeroController controller;
        private void Awake() => controller = GetComponent<ThirdPersonHeroController>();
        public void TryJump() => controller?.RequestJump(boostedJump);
        public void BoostJump() => TryJump();
    }

    public class HeroSpeedAbility : MonoBehaviour
    {
        private ThirdPersonHeroController controller;
        private void Awake() => controller = GetComponent<ThirdPersonHeroController>();
        public void Activate(float multiplier, float seconds)
        {
            if (controller) controller.StartCoroutine(SpeedRoutine(multiplier, seconds));
        }
        private IEnumerator SpeedRoutine(float multiplier, float seconds)
        {
            controller.SetSpeedMultiplier(multiplier);
            yield return new WaitForSeconds(seconds);
            if (controller) controller.SetSpeedMultiplier(1f);
        }
    }

    public class HeroTeleportAbility : MonoBehaviour
    {
        public void TeleportForward(float distance)
        {
            Vector3 destination = transform.position + transform.forward * distance;
            if (Physics.Raycast(destination + Vector3.up * 5f, Vector3.down, out RaycastHit hit, 12f))
                destination.y = hit.point.y;
            CharacterController cc = GetComponent<CharacterController>();
            if (cc) cc.enabled = false;
            transform.position = destination;
            if (cc) cc.enabled = true;
        }
    }

    public class HeroFlightAbility : MonoBehaviour
    {
        [SerializeField] private float liftSpeed = 5f;
        private bool flying;
        public void ToggleFlight() => flying = !flying;
        private void Update()
        {
            if (!flying) return;
            float vertical = Input.GetAxis("Vertical");
            transform.position += Vector3.up * liftSpeed * Time.deltaTime;
            transform.position += transform.forward * vertical * liftSpeed * Time.deltaTime;
        }
    }
}