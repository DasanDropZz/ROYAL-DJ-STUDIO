using UnityEngine;

namespace RoyalRage
{
    [RequireComponent(typeof(CharacterController))]
    public class EnemyAnimationDriver : MonoBehaviour
    {
        [SerializeField] private Animator animator;
        [SerializeField] private string speedParameter = "Speed";
        [SerializeField] private string groundedParameter = "Grounded";
        [SerializeField] private string attackTrigger = "Attack";
        [SerializeField] private string bossSlamTrigger = "BossSlam";
        private CharacterController motor;
        private Vector3 previousPosition;

        private void Awake()
        {
            motor = GetComponent<CharacterController>();
            if (!animator) animator = GetComponentInChildren<Animator>();
            previousPosition = transform.position;
        }

        private void Update()
        {
            Vector3 displacement = transform.position - previousPosition;
            displacement.y = 0f;
            float speed = Time.deltaTime > 0f ? displacement.magnitude / Time.deltaTime : 0f;
            if (animator)
            {
                animator.SetFloat(speedParameter, speed);
                animator.SetBool(groundedParameter, motor.isGrounded);
            }
            previousPosition = transform.position;
        }

        public void PlayAttack()
        {
            if (animator) animator.SetTrigger(attackTrigger);
        }

        public void PlayBossSlam()
        {
            if (animator) animator.SetTrigger(bossSlamTrigger);
        }
    }
}