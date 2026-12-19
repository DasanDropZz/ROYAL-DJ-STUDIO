using UnityEngine;

public class HeroCombatController : MonoBehaviour
{
    public Transform attackPoint;
    public float attackRadius = 1.2f;
    public int damage = 25;
    public float attackCooldown = 0.55f;
    public LayerMask enemyLayers;
    float nextAttack;

    public void Attack()
    {
        if (Time.time < nextAttack || !attackPoint) return;
        nextAttack = Time.time + attackCooldown;
        Collider[] hits = Physics.OverlapSphere(attackPoint.position, attackRadius, enemyLayers);
        foreach (Collider hit in hits)
        {
            EnemyHealth enemy = hit.GetComponentInParent<EnemyHealth>();
            if (enemy) enemy.TakeDamage(damage);
        }
    }

    void Update()
    {
        if (Input.GetKeyDown(KeyCode.J)) Attack();
    }

    void OnDrawGizmosSelected()
    {
        if (!attackPoint) return;
        Gizmos.color = Color.red;
        Gizmos.DrawWireSphere(attackPoint.position, attackRadius);
    }
}
