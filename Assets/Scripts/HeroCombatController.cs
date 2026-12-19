using UnityEngine;

public class HeroCombatController : MonoBehaviour
{
    public Transform attackPoint;
    public float attackRadius = 1.2f, attackCooldown = .48f;
    public int damage = 22;
    public LayerMask enemyLayers;
    [Header("Combo")]
    [SerializeField] private float comboWindow = 1.25f;
    [SerializeField] private int comboStepOneDamage = 22;
    [SerializeField] private int comboStepTwoDamage = 30;
    [SerializeField] private int comboFinisherDamage = 48;
    private float nextAttack, lastAttackTime;
    private int comboStep;
    private HeroAnimationDriver animationDriver;
    private ProceduralHumanoidVisual proceduralVisual;

    public int ComboStep => comboStep;

    private void Awake()
    {
        animationDriver = GetComponent<HeroAnimationDriver>();
        proceduralVisual = GetComponent<ProceduralHumanoidVisual>();
    }

    public void Attack()
    {
        if (Time.time < nextAttack || !attackPoint) return;
        if (Time.time - lastAttackTime > comboWindow) comboStep = 0;
        comboStep = comboStep % 3 + 1;
        lastAttackTime = Time.time;
        if (animationDriver) animationDriver.PlayAttack(comboStep);
        if (proceduralVisual) proceduralVisual.PlayAttack(comboStep);
        nextAttack = Time.time + attackCooldown;

        int hitDamage = comboStep == 1 ? comboStepOneDamage :
                        comboStep == 2 ? comboStepTwoDamage : comboFinisherDamage;
        Collider[] hits = Physics.OverlapSphere(attackPoint.position, attackRadius, enemyLayers);
        foreach (Collider hit in hits)
        {
            EnemyHealth enemy = hit.GetComponentInParent<EnemyHealth>();
            if (enemy) enemy.TakeDamage(hitDamage);
        }
    }

    public void MobileAttack() => Attack();
    public void ResetCombo() => comboStep = 0;
    private void Update()
    {
        if (Input.GetKeyDown(KeyCode.J)) Attack();
        if (comboStep != 0 && Time.time - lastAttackTime > comboWindow) comboStep = 0;
    }
    private void OnDrawGizmosSelected()
    {
        if (attackPoint)
        {
            Gizmos.color = Color.red;
            Gizmos.DrawWireSphere(attackPoint.position, attackRadius);
        }
    }
}