using UnityEngine;

/// <summary>
/// Connects gameplay state to a humanoid Animator Controller.
/// Animator parameters expected: Speed (float), Grounded (bool), VerticalSpeed (float),
/// Attack (trigger), Dodge (trigger), Power (trigger), Hit (trigger).
/// </summary>
[RequireComponent(typeof(CharacterController))]
public class HeroAnimationDriver : MonoBehaviour
{
    [SerializeField] private Animator animator;
    [SerializeField] private string speedParameter = "Speed";
    [SerializeField] private string groundedParameter = "Grounded";
    [SerializeField] private string verticalSpeedParameter = "VerticalSpeed";
    [SerializeField] private string attackTrigger = "Attack";
    [SerializeField] private string dodgeTrigger = "Dodge";
    [SerializeField] private string powerTrigger = "Power";
    [SerializeField] private string hitTrigger = "Hit";
    [SerializeField, Min(0.1f)] private float dampTime = .12f;

    private CharacterController motor;
    private int speedHash, groundedHash, verticalHash, attackHash, dodgeHash, powerHash, hitHash;

    private void Awake()
    {
        motor = GetComponent<CharacterController>();
        if (!animator) animator = GetComponentInChildren<Animator>();
        speedHash = Animator.StringToHash(speedParameter);
        groundedHash = Animator.StringToHash(groundedParameter);
        verticalHash = Animator.StringToHash(verticalSpeedParameter);
        attackHash = Animator.StringToHash(attackTrigger);
        dodgeHash = Animator.StringToHash(dodgeTrigger);
        powerHash = Animator.StringToHash(powerTrigger);
        hitHash = Animator.StringToHash(hitTrigger);
        if (!animator)
            Debug.LogWarning("ROYAL RAGE: HeroAnimationDriver needs a character Animator and Animator Controller.", this);
    }

    private void Update()
    {
        if (!animator || !motor) return;
        Vector3 planarVelocity = motor.velocity;
        planarVelocity.y = 0f;
        animator.SetFloat(speedHash, planarVelocity.magnitude, dampTime, Time.deltaTime);
        animator.SetBool(groundedHash, motor.isGrounded);
        animator.SetFloat(verticalHash, motor.velocity.y);
    }

    public void PlayAttack(int comboStep = 1) => Trigger(attackHash);
    public void PlayDodge() => Trigger(dodgeHash);
    public void PlayPower() => Trigger(powerHash);
    public void PlayHit() => Trigger(hitHash);

    private void Trigger(int parameterHash)
    {
        if (animator) animator.SetTrigger(parameterHash);
    }
}