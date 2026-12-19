using UnityEngine;
using System.Collections;

[RequireComponent(typeof(CharacterController))]
public class HeroDodgeAbility : MonoBehaviour
{
    [SerializeField] private float dodgeDistance = 4.2f;
    [SerializeField] private float dodgeDuration = 0.22f;
    [SerializeField] private float cooldown = 1.35f;
    [SerializeField] private float invulnerabilityDuration = 0.42f;

    private CharacterController controller;
    private HeroHealth health;
    private ThirdPersonHeroController movement;
    private HeroAnimationDriver animationDriver;
    private float nextDodgeTime;
    private bool isDodging;

    public bool IsDodging => isDodging;
    public float CooldownRemaining => Mathf.Max(0f, nextDodgeTime - Time.time);

    private void Awake()
    {
        controller = GetComponent<CharacterController>();
        health = GetComponent<HeroHealth>();
        movement = GetComponent<ThirdPersonHeroController>();
        animationDriver = GetComponent<HeroAnimationDriver>();
    }

    public bool TryDodge()
    {
        if (isDodging || Time.time < nextDodgeTime || controller == null) return false;
        Vector3 direction = movement != null
            ? new Vector3(transform.forward.x, 0f, transform.forward.z)
            : transform.forward;
        if (direction.sqrMagnitude < 0.001f) direction = transform.forward;
        StartCoroutine(DodgeRoutine(direction.normalized));
        nextDodgeTime = Time.time + cooldown;
        return true;
    }

    private IEnumerator DodgeRoutine(Vector3 direction)
    {
        isDodging = true;
        if (animationDriver) animationDriver.PlayDodge();
        health?.SetInvulnerable(invulnerabilityDuration);
        float elapsed = 0f;
        while (elapsed < dodgeDuration)
        {
            float step = dodgeDistance / Mathf.Max(0.01f, dodgeDuration) * Time.deltaTime;
            controller.Move(direction * step);
            elapsed += Time.deltaTime;
            yield return null;
        }
        isDodging = false;
    }
}