using UnityEngine;
using UnityEngine.Events;
public class EnemyHealth : MonoBehaviour
{
    public float maxHealth=100f;
    public UnityEvent onDefeated;
    private float health;
    private void Awake(){health=maxHealth;}
    public void TakeDamage(float amount)
    {
        if(health<=0f)return;
        health=Mathf.Max(0f,health-Mathf.Abs(amount));
        if(health<=0f){onDefeated?.Invoke();Destroy(gameObject,.15f);}
    }
    public void TakeDamage(int amount)=>TakeDamage((float)amount);
}