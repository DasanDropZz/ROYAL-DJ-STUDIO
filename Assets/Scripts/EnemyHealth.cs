using UnityEngine;
using UnityEngine.Events;

public class EnemyHealth : MonoBehaviour
{
    public int maxHealth = 100;
    public UnityEvent onDefeated;
    int health;

    void Awake() { health = maxHealth; }

    public void TakeDamage(int amount)
    {
        if (health <= 0) return;
        health = Mathf.Max(0, health - Mathf.Abs(amount));
        if (health == 0)
        {
            onDefeated?.Invoke();
            Destroy(gameObject, 0.15f);
        }
    }
}
