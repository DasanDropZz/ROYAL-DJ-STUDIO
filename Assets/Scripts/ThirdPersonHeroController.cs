using UnityEngine;
[RequireComponent(typeof(CharacterController))]
public class ThirdPersonHeroController : MonoBehaviour
{
    public float moveSpeed=5f, rotationSpeed=12f, gravity=-20f;
    public Transform cameraTransform;
    private CharacterController controller;
    private Vector3 velocity;
    private Vector2 mobileInput;
    private float speedMultiplier=1f, requestedJump;
    private void Awake(){controller=GetComponent<CharacterController>();}
    public void SetMobileInput(Vector2 input)=>mobileInput=Vector2.ClampMagnitude(input,1f);
    public void SetSpeedMultiplier(float value)=>speedMultiplier=Mathf.Clamp(value,.5f,5f);
    public void RequestJump(float power){if(controller.isGrounded)requestedJump=Mathf.Max(requestedJump,power);}
    private void Update()
    {
        float h=Mathf.Abs(mobileInput.x)>.001f?mobileInput.x:Input.GetAxis("Horizontal");
        float v=Mathf.Abs(mobileInput.y)>.001f?mobileInput.y:Input.GetAxis("Vertical");
        Vector3 input=new Vector3(h,0,v); if(input.sqrMagnitude>1f)input.Normalize();
        Vector3 forward=cameraTransform?cameraTransform.forward:Vector3.forward;
        Vector3 right=cameraTransform?cameraTransform.right:Vector3.right;
        forward.y=0; right.y=0;
        Vector3 move=forward.normalized*input.z+right.normalized*input.x;
        controller.Move(move*moveSpeed*speedMultiplier*Time.deltaTime);
        if(move.sqrMagnitude>.001f)transform.rotation=Quaternion.Slerp(transform.rotation,Quaternion.LookRotation(move),rotationSpeed*Time.deltaTime);
        if(controller.isGrounded&&velocity.y<0)velocity.y=-2f;
        if(requestedJump>0f&&controller.isGrounded){velocity.y=requestedJump;requestedJump=0f;}
        velocity.y+=gravity*Time.deltaTime; controller.Move(velocity*Time.deltaTime);
    }
}