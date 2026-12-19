using UnityEngine;
using UnityEngine.Events;

public class EnemyHealth : MonoBehaviour
{
    public float maxHealth = 100f;
    public UnityEvent onDefeated;
    public float CurrentHealth { get; private set; }
    public bool IsDefeated => CurrentHealth <= 0f;

    private void Awake() => CurrentHealth = maxHealth;

    public void TakeDamage(float amount)
    {
        if (IsDefeated) return;
        CurrentHealth = Mathf.Max(0f, CurrentHealth - Mathf.Abs(amount));
        if (IsDefeated)
        {
            onDefeated?.Invoke();
            Destroy(gameObject, .15f);
        }
    }

    public void TakeDamage(int amount) => TakeDamage((float)amount);
}