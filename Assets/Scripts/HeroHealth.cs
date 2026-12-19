using UnityEngine;
using UnityEngine.Events;
public class HeroHealth:MonoBehaviour
{
    [SerializeField] private float maxHealth=150f;
    [SerializeField] private UnityEvent onDefeated;
    public float CurrentHealth{get;private set;}
    private void Awake(){CurrentHealth=maxHealth;}
    public void TakeDamage(float amount)
    {
        if(CurrentHealth<=0f)return;
        CurrentHealth=Mathf.Max(0f,CurrentHealth-Mathf.Abs(amount));
        if(CurrentHealth<=0f)onDefeated?.Invoke();
    }
    public void RestoreHealth(float amount)=>CurrentHealth=Mathf.Min(maxHealth,CurrentHealth+Mathf.Abs(amount));
    public void ResetHealth()=>CurrentHealth=maxHealth;
}