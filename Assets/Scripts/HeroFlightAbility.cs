using UnityEngine;
namespace RoyalRage
{
    public class HeroFlightAbility : MonoBehaviour
    {
        [SerializeField] private float liftSpeed=5f;
        private bool flying;
        public void ToggleFlight()=>flying=!flying;
        private void Update()
        {
            if(!flying)return;
            float vertical=Input.GetAxis("Vertical");
            transform.position+=Vector3.up*liftSpeed*Time.deltaTime;
            transform.position+=transform.forward*vertical*liftSpeed*Time.deltaTime;
        }
    }
}