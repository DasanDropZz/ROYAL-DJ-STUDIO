using UnityEngine;

// Procedural placeholder humanoid made from low-poly primitives.
// Replace this builder's output with a licensed rigged character model for production.
public class ProceduralHumanoidVisual : MonoBehaviour
{
    [SerializeField] private Color outfitColor = new Color(.12f,.18f,.28f);
    [SerializeField] private Texture2D facePhoto;
    [SerializeField] private bool animateLimbs = true;
    private Transform leftArm, rightArm, leftLeg, rightLeg;
    private CharacterController motor;
    private float attackUntil;
    private int attackSide = 1;
    private Material skin, outfit, dark, accent;

    public void Configure(Color outfit, Texture2D photo)
    {
        outfitColor = outfit;
        facePhoto = photo;
        Build();
    }

    private void Awake()
    {
        motor = GetComponentInParent<CharacterController>();
        if (transform.childCount == 0) Build();
    }

    private void Build()
    {
        for (int i = transform.childCount - 1; i >= 0; i--)
            Destroy(transform.GetChild(i).gameObject);

        skin = MakeMat(new Color(.58f,.36f,.24f));
        outfit = MakeMat(outfitColor);
        dark = MakeMat(new Color(.055f,.065f,.08f));
        accent = MakeMat(new Color(.82f,.58f,.16f));

        Part(PrimitiveType.Capsule, "Torso", new Vector3(0,1.12f,0), new Vector3(.72f,.72f,.38f), outfit);
        Part(PrimitiveType.Sphere, "Neck", new Vector3(0,1.64f,0), new Vector3(.22f,.22f,.22f), skin);
        Part(PrimitiveType.Sphere, "Head", new Vector3(0,1.91f,0), new Vector3(.48f,.55f,.43f), skin);
        Part(PrimitiveType.Sphere, "Hair", new Vector3(0,2.15f,-.025f), new Vector3(.49f,.25f,.44f), dark);
        Part(PrimitiveType.Cube, "Belt", new Vector3(0,.68f,0), new Vector3(.72f,.12f,.4f), dark);
        Part(PrimitiveType.Cube, "ChestEmblem", new Vector3(0,1.25f,.205f), new Vector3(.18f,.22f,.035f), accent);

        leftArm = LimbPivot("LeftArm", new Vector3(-.48f,1.48f,0), PrimitiveType.Capsule,
            new Vector3(-.02f,-.31f,0), new Vector3(.22f,.42f,.22f), outfit);
        rightArm = LimbPivot("RightArm", new Vector3(.48f,1.48f,0), PrimitiveType.Capsule,
            new Vector3(.02f,-.31f,0), new Vector3(.22f,.42f,.22f), outfit);
        Part(PrimitiveType.Sphere, "LeftHand", new Vector3(-.5f,.98f,.02f), new Vector3(.2f,.2f,.2f), skin);
        Part(PrimitiveType.Sphere, "RightHand", new Vector3(.5f,.98f,.02f), new Vector3(.2f,.2f,.2f), skin);

        leftLeg = LimbPivot("LeftLeg", new Vector3(-.2f,.65f,0), PrimitiveType.Capsule,
            new Vector3(0,-.29f,0), new Vector3(.28f,.42f,.3f), dark);
        rightLeg = LimbPivot("RightLeg", new Vector3(.2f,.65f,0), PrimitiveType.Capsule,
            new Vector3(0,-.29f,0), new Vector3(.28f,.42f,.3f), dark);
        Part(PrimitiveType.Cube, "LeftShoe", new Vector3(-.2f,.12f,.08f), new Vector3(.32f,.18f,.48f), accent);
        Part(PrimitiveType.Cube, "RightShoe", new Vector3(.2f,.12f,.08f), new Vector3(.32f,.18f,.48f), accent);

        if (facePhoto)
        {
            GameObject face = GameObject.CreatePrimitive(PrimitiveType.Quad);
            face.name = "CustomPhotoFacePreview";
            face.transform.SetParent(transform, false);
            face.transform.localPosition = new Vector3(0,1.91f,.218f);
            face.transform.localRotation = Quaternion.Euler(0f,180f,0f);
            face.transform.localScale = new Vector3(.34f,.38f,1f);
            Collider col = face.GetComponent<Collider>();
            if (col) Destroy(col);
            Material photoMat = new Material(Shader.Find("Unlit/Texture"));
            photoMat.mainTexture = facePhoto;
            face.GetComponent<Renderer>().material = photoMat;
        }
    }

    private Transform LimbPivot(string name, Vector3 pos, PrimitiveType type, Vector3 childPos, Vector3 scale, Material mat)
    {
        GameObject pivot = new GameObject(name);
        pivot.transform.SetParent(transform, false);
        pivot.transform.localPosition = pos;
        GameObject limb = GameObject.CreatePrimitive(type);
        limb.transform.SetParent(pivot.transform, false);
        limb.transform.localPosition = childPos;
        limb.transform.localScale = scale;
        RemoveCollider(limb);
        limb.GetComponent<Renderer>().material = mat;
        return pivot.transform;
    }

    private GameObject Part(PrimitiveType type, string name, Vector3 pos, Vector3 scale, Material mat)
    {
        GameObject part = GameObject.CreatePrimitive(type);
        part.name = name;
        part.transform.SetParent(transform, false);
        part.transform.localPosition = pos;
        part.transform.localScale = scale;
        RemoveCollider(part);
        part.GetComponent<Renderer>().material = mat;
        return part;
    }

    private void RemoveCollider(GameObject item)
    {
        Collider col = item.GetComponent<Collider>();
        if (col) Destroy(col);
    }

    private Material MakeMat(Color color)
    {
        Shader shader = Shader.Find("Universal Render Pipeline/Lit");
        if (!shader) shader = Shader.Find("Standard");
        Material mat = new Material(shader);
        mat.color = color;
        return mat;
    }

    public void PlayAttack(int combo)
    {
        attackSide = combo == 2 ? -1 : 1;
        attackUntil = Time.time + .28f;
    }

    private void LateUpdate()
    {
        if (!animateLimbs || !leftArm || !rightArm || !leftLeg || !rightLeg) return;
        float speed = motor ? new Vector3(motor.velocity.x,0,motor.velocity.z).magnitude : 0f;
        float phase = Time.time * 9f;
        float swing = Mathf.Sin(phase) * Mathf.Clamp01(speed / 3f) * .65f;
        leftLeg.localRotation = Quaternion.Euler(swing * Mathf.Rad2Deg,0,0);
        rightLeg.localRotation = Quaternion.Euler(-swing * Mathf.Rad2Deg,0,0);
        leftArm.localRotation = Quaternion.Euler(-swing * Mathf.Rad2Deg,0,0);
        rightArm.localRotation = Quaternion.Euler(swing * Mathf.Rad2Deg,0,0);
        if (Time.time < attackUntil)
        {
            Transform arm = attackSide > 0 ? rightArm : leftArm;
            arm.localRotation = Quaternion.Euler(-105f,0,attackSide * -12f);
        }
    }
}