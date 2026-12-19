using UnityEngine;
public class HeroCombatController : MonoBehaviour
{
    public Transform attackPoint;
    public float attackRadius=1.2f, attackCooldown=.55f;
    public int damage=25;
    public LayerMask enemyLayers;
    private float nextAttack;
    public void Attack()
    {
        if(Time.time<nextAttack||!attackPoint)return;
        nextAttack=Time.time+attackCooldown;
        foreach(Collider hit in Physics.OverlapSphere(attackPoint.position,attackRadius,enemyLayers))
        {EnemyHealth enemy=hit.GetComponentInParent<EnemyHealth>();if(enemy)enemy.TakeDamage(damage);}
    }
    public void MobileAttack()=>Attack();
    private void Update(){if(Input.GetKeyDown(KeyCode.J))Attack();}
    private void OnDrawGizmosSelected(){if(attackPoint){Gizmos.color=Color.red;Gizmos.DrawWireSphere(attackPoint.position,attackRadius);}}
}