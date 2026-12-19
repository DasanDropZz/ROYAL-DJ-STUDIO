using UnityEngine;

namespace RoyalRage
{
    [RequireComponent(typeof(CharacterController))]
    [RequireComponent(typeof(EnemyHealth))]
    public class RoyalRageBossAI : MonoBehaviour
    {
        [Header("Target")]
        [SerializeField] private Transform target;
        [Header("Movement")]
        [SerializeField] private float detectRange = 24f;
        [SerializeField] private float moveSpeed = 2.4f;
        [SerializeField] private float attackRange = 3.2f;
        [Header("Boss attacks")]
        [SerializeField] private float attackCooldown = 3.2f;
        [SerializeField] private float slamRadius = 4.2f;
        [SerializeField] private float slamDamage = 24f;
        [SerializeField] private float telegraphTime = .9f;
        [SerializeField] private float phaseTwoHealthPercent = .45f;
        private CharacterController motor;
        private EnemyHealth health;
        private EnemyAnimationDriver animationDriver;
        private ProceduralEnemyVisual proceduralVisual;
        private float nextAttack;
        private float attackWindup;
        private bool windingUp;
        private Renderer[] renderers;
        private Color[] originalColors;

        public void SetTarget(Transform value) => target = value;

        private void Awake()
        {
            motor = GetComponent<CharacterController>();
            health = GetComponent<EnemyHealth>();
            animationDriver = GetComponent<EnemyAnimationDriver>();
            proceduralVisual = GetComponent<ProceduralEnemyVisual>();
            renderers = GetComponentsInChildren<Renderer>();
            originalColors = new Color[renderers.Length];
            for (int i = 0; i < renderers.Length; i++)
                originalColors[i] = renderers[i].material.color;
        }

        private void Update()
        {
            if (!target || health.IsDefeated) return;
            Vector3 delta = target.position - transform.position;
            delta.y = 0f;
            float distance = delta.magnitude;
            if (distance > detectRange) return;

            bool enraged = health.CurrentHealth <= health.maxHealth * phaseTwoHealthPercent;
            float speed = moveSpeed * (enraged ? 1.55f : 1f);

            if (windingUp)
            {
                attackWindup -= Time.deltaTime;
                if (attackWindup <= 0f) PerformSlam();
                return;
            }

            if (distance > attackRange)
            {
                Vector3 direction = delta.normalized;
                motor.SimpleMove(direction * speed);
                if (direction.sqrMagnitude > .01f)
                    transform.rotation = Quaternion.Slerp(transform.rotation, Quaternion.LookRotation(direction), 7f * Time.deltaTime);
            }
            else if (Time.time >= nextAttack)
            {
                nextAttack = Time.time + (enraged ? attackCooldown * .72f : attackCooldown);
                windingUp = true;
                if (animationDriver) animationDriver.PlayBossSlam();
                if (proceduralVisual) proceduralVisual.PlayBossSlam();
                attackWindup = enraged ? telegraphTime * .7f : telegraphTime;
                SetWarning(true);
            }
        }

        private void PerformSlam()
        {
            windingUp = false;
            SetWarning(false);
            Collider[] hits = Physics.OverlapSphere(transform.position, slamRadius);
            foreach (Collider hit in hits)
            {
                HeroHealth hero = hit.GetComponentInParent<HeroHealth>();
                if (hero && Vector3.Distance(hero.transform.position, transform.position) <= slamRadius)
                    hero.TakeDamage(slamDamage);
            }
        }

        private void SetWarning(bool active)
        {
            for (int i = 0; i < renderers.Length; i++)
                if (renderers[i]) renderers[i].material.color = active ? new Color(1f, .22f, .08f) : originalColors[i];
        }

        private void OnDrawGizmosSelected()
        {
            Gizmos.color = new Color(1f, .15f, .05f, .35f);
            Gizmos.DrawWireSphere(transform.position, slamRadius);
        }
    }
}