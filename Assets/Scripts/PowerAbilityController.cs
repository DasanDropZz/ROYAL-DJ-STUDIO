using System.Collections;
using UnityEngine;

namespace RoyalRage
{
    public class PowerAbilityController : MonoBehaviour
    {
        [SerializeField] private Transform castPoint;
        [SerializeField] private LayerMask targetMask = ~0;
        [SerializeField] private float punchRadius = 3f;
        [SerializeField] private float abilityCooldown = 1.25f;
        [SerializeField] private float projectileSpeed = 18f;
        [SerializeField] private GameObject energyProjectilePrefab;
        [SerializeField] private ParticleSystem rageBurst;
        private float nextUseTime;
        private PowerUnlockProgression progression;

        private void Awake() => progression = GetComponent<PowerUnlockProgression>();

        private void Update() { if (Input.GetKeyDown(KeyCode.K)) TryUseCurrentPower(); }

        public void Configure(Transform origin, LayerMask mask, GameObject projectilePrefab = null)
        {
            castPoint = origin;
            targetMask = mask;
            energyProjectilePrefab = projectilePrefab;
        }

        public bool TryUseCurrentPower()
        {
            if (Time.time < nextUseTime) return false;
            int level = progression ? progression.CurrentLevel : 1;
            nextUseTime = Time.time + abilityCooldown;
            switch (level)
            {
                case 1: DamageInRadius(22f, punchRadius, 1.6f); break;
                case 2: DamageInRadius(30f, 5f, 0.5f); break;
                case 3: DamageInRadius(38f, 7f, 0.2f); break;
                case 4: GetComponent<HeroJumpAbility>()?.BoostJump(); break;
                case 5: GetComponent<HeroFlightAbility>()?.ToggleFlight(); break;
                case 6: FireProjectile(45f); break;
                case 7: FireProjectile(60f); break;
                case 8: GetComponent<HeroSpeedAbility>()?.Activate(5f, 4f); break;
                case 9: GetComponent<HeroTeleportAbility>()?.TeleportForward(9f); break;
                default: DamageInRadius(100f, 10f, 0.25f); if (rageBurst) rageBurst.Play(); break;
            }
            return true;
        }

        private void DamageInRadius(float damage, float radius, float force)
        {
            Vector3 origin = castPoint ? castPoint.position : transform.position + Vector3.up;
            foreach (Collider hit in Physics.OverlapSphere(origin, radius, targetMask))
            {
                if (hit.transform.root == transform.root) continue;
                EnemyHealth enemy = hit.GetComponentInParent<EnemyHealth>();
                if (enemy) enemy.TakeDamage(damage);
                Rigidbody body = hit.attachedRigidbody;
                if (body) body.AddExplosionForce(500f * force, origin, radius);
            }
        }

        private void FireProjectile(float damage)
        {
            if (!energyProjectilePrefab || !castPoint) return;
            GameObject shot = Instantiate(energyProjectilePrefab, castPoint.position, castPoint.rotation);
            EnergyProjectile projectile = shot.GetComponent<EnergyProjectile>();
            if (projectile) projectile.Launch(castPoint.forward, projectileSpeed, damage, targetMask);
            shot.SetActive(true);
        }
    }
}