using UnityEngine;

namespace RoyalRage
{
    // Lightweight procedural gang/boss model for the playable prototype.
    public class ProceduralEnemyVisual : MonoBehaviour
    {
        private Transform torso, head, leftArm, rightArm, leftLeg, rightLeg;
        private CharacterController motor;
        private Material bodyMat, accentMat, skinMat;
        private bool boss;
        private float poseUntil;
        private bool slamPose;

        public void Configure(bool isBoss, Color bodyColor)
        {
            boss = isBoss;
            bodyMat = Make(bodyColor);
            accentMat = Make(isBoss ? new Color(1f,.48f,.05f) : new Color(.12f,.13f,.16f));
            skinMat = Make(new Color(.55f,.34f,.24f));
            motor = GetComponent<CharacterController>();
            float s = isBoss ? 1.28f : 1f;
            torso = Part("Gang_Torso", PrimitiveType.Capsule, new Vector3(0,1.18f,0), new Vector3(.78f,.58f,.43f)*s, bodyMat);
            Part("Gang_Armor", PrimitiveType.Cube, new Vector3(0,1.3f,.31f), new Vector3(.62f,.48f,.12f)*s, accentMat);
            head = Part("Gang_Head", PrimitiveType.Sphere, new Vector3(0,2.03f,0), Vector3.one*.48f*s, skinMat);
            Part("Gang_Hair", PrimitiveType.Sphere, new Vector3(0,2.22f,-.04f), new Vector3(.5f,.22f,.5f)*s, accentMat);
            Part("Gang_Belt", PrimitiveType.Cube, new Vector3(0,.73f,0), new Vector3(.72f,.13f,.45f)*s, accentMat);
            leftArm = Part("Gang_LeftArm", PrimitiveType.Capsule, new Vector3(-.55f,1.22f,0), new Vector3(.22f,.55f,.22f)*s, bodyMat);
            rightArm = Part("Gang_RightArm", PrimitiveType.Capsule, new Vector3(.55f,1.22f,0), new Vector3(.22f,.55f,.22f)*s, bodyMat);
            leftLeg = Part("Gang_LeftLeg", PrimitiveType.Capsule, new Vector3(-.22f,.38f,0), new Vector3(.25f,.48f,.25f)*s, accentMat);
            rightLeg = Part("Gang_RightLeg", PrimitiveType.Capsule, new Vector3(.22f,.38f,0), new Vector3(.25f,.48f,.25f)*s, accentMat);
            if (boss)
            {
                Part("Boss_Shoulder_Left", PrimitiveType.Sphere, new Vector3(-.68f,1.58f,0), Vector3.one*.34f, accentMat);
                Part("Boss_Shoulder_Right", PrimitiveType.Sphere, new Vector3(.68f,1.58f,0), Vector3.one*.34f, accentMat);
                Part("Boss_Chest_Core", PrimitiveType.Sphere, new Vector3(0,1.3f,.42f), Vector3.one*.19f, Make(new Color(1f,.12f,.02f)));
            }
        }

        private void Update()
        {
            if (!motor || !torso) return;
            float speed = new Vector3(motor.velocity.x,0,motor.velocity.z).magnitude;
            float swing = Mathf.Sin(Time.time * (speed > .2f ? 9f : 2f)) * (speed > .2f ? .48f : .04f);
            leftArm.localRotation = Quaternion.Euler(swing * Mathf.Rad2Deg,0,0);
            rightArm.localRotation = Quaternion.Euler(-swing * Mathf.Rad2Deg,0,0);
            leftLeg.localRotation = Quaternion.Euler(-swing * Mathf.Rad2Deg,0,0);
            rightLeg.localRotation = Quaternion.Euler(swing * Mathf.Rad2Deg,0,0);
            if (Time.time < poseUntil)
            {
                float pulse = Mathf.Sin(Time.time * 18f) * .12f;
                if (slamPose)
                {
                    leftArm.localRotation = Quaternion.Euler(-115f + pulse*50f,0,-18f);
                    rightArm.localRotation = Quaternion.Euler(-115f + pulse*50f,0,18f);
                }
                else
                {
                    leftArm.localRotation = Quaternion.Euler(-25f,0,-65f);
                    rightArm.localRotation = Quaternion.Euler(-25f,0,65f);
                }
            }
        }

        public void PlayAttack() { slamPose = false; poseUntil = Time.time + .32f; }
        public void PlayBossSlam() { slamPose = true; poseUntil = Time.time + .95f; }

        private Transform Part(string partName, PrimitiveType type, Vector3 localPosition, Vector3 scale, Material material)
        {
            GameObject item = GameObject.CreatePrimitive(type);
            item.name = partName;
            item.transform.SetParent(transform,false);
            item.transform.localPosition = localPosition;
            item.transform.localScale = scale;
            Renderer renderer = item.GetComponent<Renderer>();
            renderer.material = material;
            Collider collider = item.GetComponent<Collider>();
            if (collider) Destroy(collider);
            return item.transform;
        }

        private Material Make(Color color)
        {
            Shader shader = Shader.Find("Universal Render Pipeline/Lit");
            if (!shader) shader = Shader.Find("Standard");
            Material material = new Material(shader);
            material.color = color;
            return material;
        }
    }
}