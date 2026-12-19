using UnityEngine;

namespace RoyalRage
{
    [RequireComponent(typeof(CharacterController))]
    public class EnemyChaseAI : MonoBehaviour
    {
        [SerializeField] private Transform target;
        [SerializeField] private float detectRange = 16f;
        [SerializeField] private float moveSpeed = 2.8f;
        [SerializeField] private float attackRange = 1.8f;
        [SerializeField] private float attackCooldown = 1.4f;
        [SerializeField] private float attackDamage = 8f;
        private CharacterController motor;
        private EnemyAnimationDriver animationDriver;
        private ProceduralEnemyVisual proceduralVisual;
        private float nextAttack;

        public void SetTarget(Transform value) => target = value;

        private void Awake()
        {
            motor = GetComponent<CharacterController>();
            animationDriver = GetComponent<EnemyAnimationDriver>();
            proceduralVisual = GetComponent<ProceduralEnemyVisual>();
        }
        private void Update()
        {
            if (!target || Vector3.Distance(transform.position, target.position) > detectRange) return;
            Vector3 delta = target.position - transform.position;
            delta.y = 0;
            if (delta.sqrMagnitude > attackRange * attackRange)
            {
                Vector3 direction = delta.normalized;
                motor.SimpleMove(direction * moveSpeed);
                if (direction.sqrMagnitude > 0.01f)
                    transform.rotation = Quaternion.Slerp(transform.rotation, Quaternion.LookRotation(direction), 8f * Time.deltaTime);
            }
            else if (Time.time >= nextAttack)
            {
                nextAttack = Time.time + attackCooldown;
                if (animationDriver) animationDriver.PlayAttack();
                if (proceduralVisual) proceduralVisual.PlayAttack();
                target.SendMessage("TakeDamage", attackDamage, SendMessageOptions.DontRequireReceiver);
            }
        }
    }
}