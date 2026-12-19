using UnityEngine;

namespace RoyalRage
{
    public class EnergyProjectile : MonoBehaviour
    {
        [SerializeField] private float lifetime = 4f;
        private float damage;
        private LayerMask mask;
        private Vector3 velocity;

        public void Launch(Vector3 direction, float speed, float hitDamage, LayerMask targetMask)
        {
            velocity = direction.normalized * speed;
            damage = hitDamage;
            mask = targetMask;
            Destroy(gameObject, lifetime);
        }

        private void Update()
        {
            float distance = velocity.magnitude * Time.deltaTime;
            if (Physics.Raycast(transform.position, velocity.normalized, out RaycastHit hit, distance, mask))
            {
                EnemyHealth enemy = hit.collider.GetComponentInParent<EnemyHealth>();
                if (enemy) enemy.TakeDamage(damage);
                Destroy(gameObject);
                return;
            }
            transform.position += velocity * Time.deltaTime;
        }
    }
}