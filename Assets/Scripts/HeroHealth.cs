using UnityEngine;
using UnityEngine.Events;
using System.Collections;

public class HeroHealth : MonoBehaviour
{
    [SerializeField] private float maxHealth = 150f;
    [SerializeField] private UnityEvent onDefeated = new UnityEvent();
    public float CurrentHealth { get; private set; }
    public float MaxHealth => maxHealth;
    public bool IsInvulnerable { get; private set; }
    private Coroutine invulnerabilityRoutine;

    private void Awake()
    {
        CurrentHealth = maxHealth;
    }

    public void TakeDamage(float amount)
    {
        if (CurrentHealth <= 0f || IsInvulnerable) return;
        CurrentHealth = Mathf.Max(0f, CurrentHealth - Mathf.Abs(amount));
        if (CurrentHealth <= 0f) onDefeated?.Invoke();
    }

    public void SetInvulnerable(float duration)
    {
        if (invulnerabilityRoutine != null)
            StopCoroutine(invulnerabilityRoutine);
        invulnerabilityRoutine = StartCoroutine(InvulnerabilityWindow(duration));
    }

    private IEnumerator InvulnerabilityWindow(float duration)
    {
        IsInvulnerable = true;
        yield return new WaitForSeconds(Mathf.Max(0.01f, duration));
        IsInvulnerable = false;
        invulnerabilityRoutine = null;
    }

    public void RestoreHealth(float amount) =>
        CurrentHealth = Mathf.Min(maxHealth, CurrentHealth + Mathf.Abs(amount));

    public void ResetHealth()
    {
        CurrentHealth = maxHealth;
        IsInvulnerable = false;
        if (invulnerabilityRoutine != null)
        {
            StopCoroutine(invulnerabilityRoutine);
            invulnerabilityRoutine = null;
        }
    }
}