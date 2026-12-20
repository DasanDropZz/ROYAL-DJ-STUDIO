using UnityEngine;
using RoyalRage;

// Creates a playable greybox test scene when added to an empty Unity scene.
public class RoyalRagePrototypeBootstrap : MonoBehaviour
{
    [Header("Prototype layout")]
    [SerializeField] private int cityBlocks = 4;
    [SerializeField] private int enemies = 5;
    [SerializeField] private bool buildOnStart = true;
    private Transform player;
    private RoyalRageFrontEnd frontEnd;

    private void Awake()
    {
        // Keep the prototype in landscape and use the full display area on phones.
        Screen.autorotateToPortrait = false;
        Screen.autorotateToPortraitUpsideDown = false;
        Screen.autorotateToLandscapeLeft = true;
        Screen.autorotateToLandscapeRight = false;
        Screen.orientation = ScreenOrientation.LandscapeLeft;
        Screen.fullScreen = true;
        Screen.sleepTimeout = SleepTimeout.NeverSleep;
    }

    private void Start()
    {
        frontEnd = GetComponent<RoyalRageFrontEnd>();
        if (!frontEnd) frontEnd = gameObject.AddComponent<RoyalRageFrontEnd>();
        frontEnd.Initialize(this);
        // The front end starts the prototype after the player chooses PLAY STORY.
    }

    [ContextMenu("Build ROYAL RAGE Prototype")]
    public void BuildPrototype()
    {
        if (GameObject.Find("RR_Prototype_Generated")) return;
        GameObject root = new GameObject("RR_Prototype_Generated");
        CreateCity(root.transform);
        CreatePlayer(root.transform);
        CreateCamera();
        CreateEnemies(root.transform);
        CreateMissionRoute(root.transform);
        CreateLighting();
        gameObject.AddComponent<PrototypeTouchHud>();
        Debug.Log("ROYAL RAGE greybox prototype generated. Use WASD/arrow keys, J to punch, and K to use power.");
    }

    private void CreateCity(Transform root)
    {
        Material ground = MakeMaterial(new Color(.22f,.24f,.25f));
        Material asphalt = MakeMaterial(new Color(.09f,.10f,.12f));
        Material concrete = MakeMaterial(new Color(.55f,.53f,.48f));
        Material warm = MakeMaterial(new Color(.72f,.43f,.22f));
        Material cream = MakeMaterial(new Color(.78f,.72f,.58f));
        Material blue = MakeMaterial(new Color(.22f,.39f,.52f));

        Cube("CityGround",new Vector3(0,-.6f,0),new Vector3(150,1,150),ground,root);
        Cube("MainRoad",new Vector3(0,-.08f,0),new Vector3(12,.12f,140),asphalt,root);
        Cube("CrossRoad",new Vector3(0,-.06f,0),new Vector3(140,.14f,10),asphalt,root);

        for(int i=0;i<cityBlocks;i++)
        for(int side=-1;side<=1;side+=2)
        {
            float z=-42f+i*28f;
            float x=side*18f;
            float height=Random.Range(9f,25f);
            Material facade=(i+side)%3==0?warm:((i+side)%3==1?cream:blue);
            Cube("Chennai_Block_Building",new Vector3(x,height*.5f,z),new Vector3(Random.Range(9f,13f),height,Random.Range(10f,16f)),facade,root);
            Cube("Building_Roof",new Vector3(x,height+.35f,z),new Vector3(5,.7f,5),concrete,root);
            for(int floor=1;floor<Mathf.FloorToInt(height/3.2f);floor++)
            {
                float wy=floor*3.2f;
                Cube("WindowBand",new Vector3(x,wy,z-7.6f),new Vector3(2.4f,1.15f,.08f),asphalt,root);
            }
        }

        // Roadside footpaths and simple storefronts.
        Cube("Footpath_Left",new Vector3(-8f,.08f,0),new Vector3(3,.3f,140),concrete,root);
        Cube("Footpath_Right",new Vector3(8f,.08f,0),new Vector3(3,.3f,140),concrete,root);
        for(int i=0;i<12;i++)
        {
            float z=-55+i*10;
            Cube("StreetShop",new Vector3((i%2==0?-12f:12f),1.6f,z),new Vector3(5,3.2f,6),i%2==0?warm:blue,root);
            Cube("ShopAwning",new Vector3((i%2==0?-12f:12f),3.1f,z),new Vector3(5.4f,.25f,6.2f),cream,root);
        }
        // Simple street markings.
        for(int i=0;i<22;i++) Cube("Road_Dash",new Vector3(0,.015f,-65+i*6),new Vector3(.18f,.025f,2.5f),cream,root);
        // Chennai-inspired street furniture: lamps, shade trees and a neighbourhood sign.
        Material poleMat=MakeMaterial(new Color(.16f,.18f,.20f));
        Material leafMat=MakeMaterial(new Color(.10f,.28f,.16f));
        Material signMat=MakeMaterial(new Color(.10f,.24f,.20f));
        for(int i=0;i<7;i++)
        {
            float z=-48f+i*16f;
            for(int side=-1;side<=1;side+=2)
            {
                float x=side*10.2f;
                GameObject pole=GameObject.CreatePrimitive(PrimitiveType.Cylinder);
                pole.name="Street_Lamp_Post";
                pole.transform.SetParent(root);
                pole.transform.position=new Vector3(x,3.1f,z);
                pole.transform.localScale=new Vector3(.10f,3.1f,.10f);
                pole.GetComponent<Renderer>().material=poleMat;
                Cube("Lamp_Arm",new Vector3(x-side*.55f,6.0f,z),new Vector3(1.1f,.10f,.10f),poleMat,root);
                GameObject lamp=GameObject.CreatePrimitive(PrimitiveType.Sphere);
                lamp.name="Street_Lamp";
                lamp.transform.SetParent(root);
                lamp.transform.position=new Vector3(x-side*1.05f,5.9f,z);
                lamp.transform.localScale=Vector3.one*.28f;
                lamp.GetComponent<Renderer>().material=cream;
            }
        }
        for(int i=0;i<6;i++)
        {
            float z=-38f+i*22f;
            float x=(i%2==0?-11f:11f);
            GameObject trunk=GameObject.CreatePrimitive(PrimitiveType.Cylinder);
            trunk.name="Roadside_Tree_Trunk";
            trunk.transform.SetParent(root);
            trunk.transform.position=new Vector3(x,1.4f,z);
            trunk.transform.localScale=new Vector3(.28f,1.4f,.28f);
            trunk.GetComponent<Renderer>().material=warm;
            GameObject crown=GameObject.CreatePrimitive(PrimitiveType.Sphere);
            crown.name="Roadside_Tree_Canopy";
            crown.transform.SetParent(root);
            crown.transform.position=new Vector3(x,3.5f,z);
            crown.transform.localScale=new Vector3(2.8f,2.4f,2.8f);
            crown.GetComponent<Renderer>().material=leafMat;
        }
        GameObject neighbourhoodSign=Cube("ROYAL_NAGAR_Sign",new Vector3(-9f,3.4f,-59f),new Vector3(.25f,2.2f,7f),signMat,root);
        TextMesh signText=new GameObject("Sign_Text").AddComponent<TextMesh>();
        signText.transform.SetParent(neighbourhoodSign.transform,false);
        signText.transform.localPosition=new Vector3(0,0,-.53f);
        signText.transform.localRotation=Quaternion.Euler(0,90,0);
        signText.text="ROYAL NAGAR";
        signText.fontSize=48;
        signText.characterSize=.12f;
        signText.anchor=TextAnchor.MiddleCenter;
        signText.color=Color.white;
    }

    private void CreatePlayer(Transform root)
    {
        GameObject hero=GameObject.CreatePrimitive(PrimitiveType.Capsule);
        hero.name="ROYAL_RAGE_Player";
        hero.transform.SetParent(root);
        hero.transform.position=new Vector3(0,.1f,-18);
        hero.tag="Player";
        hero.GetComponent<Renderer>().enabled=false;
        Texture2D customHeroPhoto=RoyalRageFrontEnd.LoadCustomHeroPhoto();
        ProceduralHumanoidVisual heroVisual=hero.AddComponent<ProceduralHumanoidVisual>();
        heroVisual.Configure(RoyalRageFrontEnd.GetSelectedHeroColor(),customHeroPhoto);
        Destroy(hero.GetComponent<CapsuleCollider>());
        CharacterController motor=hero.AddComponent<CharacterController>();
        motor.height=2f; motor.radius=.42f; motor.center=new Vector3(0,1f,0);
        player=hero.transform;

        ThirdPersonHeroController movement=hero.AddComponent<ThirdPersonHeroController>();
        hero.AddComponent<PowerUnlockProgression>();
        hero.AddComponent<HeroCombatController>();
        hero.AddComponent<HeroAnimationDriver>();
        hero.AddComponent<HeroHealth>();
        hero.AddComponent<HeroDodgeAbility>();
        hero.AddComponent<HeroJumpAbility>();
        hero.AddComponent<HeroSpeedAbility>();
        hero.AddComponent<HeroTeleportAbility>();
        hero.AddComponent<HeroFlightAbility>();
        PowerAbilityController powers=hero.AddComponent<PowerAbilityController>();
        PowerAbilityVisuals powerVisuals=hero.AddComponent<PowerAbilityVisuals>();
        GameObject cast=new GameObject("PowerCastPoint");
        cast.transform.SetParent(hero.transform);
        cast.transform.localPosition=new Vector3(0,1.35f,.8f);
        GameObject attack=new GameObject("AttackPoint");
        attack.transform.SetParent(hero.transform);
        attack.transform.localPosition=new Vector3(0,1f,.9f);
        HeroCombatController combat=hero.GetComponent<HeroCombatController>();
        combat.attackPoint=attack.transform;
        combat.enemyLayers=~(1<<hero.layer);
        GameObject projectilePrefab=GameObject.CreatePrimitive(PrimitiveType.Sphere);
        projectilePrefab.name="EnergyProjectile_Template";
        projectilePrefab.transform.SetParent(root);
        projectilePrefab.transform.localScale=Vector3.one*.35f;
        projectilePrefab.AddComponent<EnergyProjectile>();
        projectilePrefab.SetActive(false);
        powers.Configure(cast.transform,~(1<<hero.layer),projectilePrefab);
        powerVisuals.Configure(cast.transform);
        movement.cameraTransform=Camera.main?Camera.main.transform:null;
    }

    private void CreateCamera()
    {
        GameObject cameraObject=Camera.main?Camera.main.gameObject:new GameObject("Main Camera");
        cameraObject.tag="MainCamera";
        Camera camera=cameraObject.GetComponent<Camera>();
        if(!camera)camera=cameraObject.AddComponent<Camera>();
        if(!cameraObject.GetComponent<AudioListener>())cameraObject.AddComponent<AudioListener>();
        ThirdPersonCamera follow=cameraObject.GetComponent<ThirdPersonCamera>();
        if(!follow)follow=cameraObject.AddComponent<ThirdPersonCamera>();
        follow.target=player;
        cameraObject.transform.position=player.position+new Vector3(0,3.5f,-6f);
        cameraObject.transform.LookAt(player.position+Vector3.up*1.5f);
        ThirdPersonHeroController controller=player.GetComponent<ThirdPersonHeroController>();
        controller.cameraTransform=cameraObject.transform;
    }

    private void CreateEnemies(Transform root)
    {
        for(int i=0;i<enemies;i++)
        {
            GameObject enemy=GameObject.CreatePrimitive(PrimitiveType.Capsule);
            enemy.name="Street_Gang_Enemy_"+(i+1);
            enemy.transform.SetParent(root);
            enemy.transform.position=new Vector3((i%2==0?-4f:4f),.1f,8f+i*7f);
            enemy.GetComponent<Renderer>().enabled=false;
            Destroy(enemy.GetComponent<CapsuleCollider>());
            CharacterController cc=enemy.AddComponent<CharacterController>();
            cc.height=2f; cc.radius=.42f; cc.center=new Vector3(0,1f,0);
            EnemyHealth enemyHealth=enemy.AddComponent<EnemyHealth>();
            ProceduralEnemyVisual enemyVisual=enemy.AddComponent<ProceduralEnemyVisual>();
            bool isBossVisual = i==enemies-1;
            Color gangColor = isBossVisual ? new Color(.16f,.055f,.045f) : new Color(.38f,.10f,.12f);
            enemyVisual.Configure(isBossVisual,gangColor);
            enemy.AddComponent<EnemyAnimationDriver>();
            if(i==enemies-1)
            {
                enemy.name="ROYAL_RAGE_BOSS";
                enemy.transform.localScale=new Vector3(1.55f,1.8f,1.55f);
                enemyHealth.SetMaxHealth(350f);
                RoyalRageBossAI boss=enemy.AddComponent<RoyalRageBossAI>();
                boss.SetTarget(player);
            }
            else
            {
                EnemyChaseAI ai=enemy.AddComponent<EnemyChaseAI>();
                ai.SetTarget(player);
            }
        }
    }

    private void CreateMissionRoute(Transform root)
    {
        GameObject managerObject=new GameObject("Story_Mission_Manager");
        managerObject.transform.SetParent(root);
        StoryMissionManager manager=managerObject.AddComponent<StoryMissionManager>();
        StoryMissionManager.Mission[] route=new StoryMissionManager.Mission[3];
        string[] titles={"First Day in Chennai","Clear the Street Gang","Protect the Neighbourhood"};
        string[] objectives={"Reach the marked meeting point.","Defeat the gang members blocking the road.","Reach the neighbourhood safe zone."};
        for(int i=0;i<route.Length;i++)
        {
            route[i]=new StoryMissionManager.Mission();
            route[i].title=titles[i];
            route[i].objective=objectives[i];
            route[i].unlockPowerLevel=i+1;
            GameObject marker=new GameObject("Mission_Objective_"+(i+1));
            marker.transform.SetParent(root);
            marker.transform.position=new Vector3(0,1f,22f+i*30f);
            SphereCollider trigger=marker.AddComponent<SphereCollider>();
            trigger.isTrigger=true; trigger.radius=3.5f;
            MissionObjectiveTrigger objective=marker.AddComponent<MissionObjectiveTrigger>();
            objective.Configure(manager,i);
        }
        manager.Configure(route,player.GetComponent<PowerUnlockProgression>());

        // The gang-clear mission is completed only after every spawned gang member,
        // including the final boss, has been defeated.
        EnemyHealth[] trackedEnemies = root.GetComponentsInChildren<EnemyHealth>();
        manager.ConfigureEnemyDefeatObjective(trackedEnemies.Length);
        foreach (EnemyHealth enemy in trackedEnemies)
            manager.TrackEnemy(enemy);

        manager.BeginOrResumeMission();
    }

    private void CreateLighting()
    {
        if(!FindObjectOfType<Light>())
        {
            GameObject sun=new GameObject("Chennai_Sunlight");
            Light light=sun.AddComponent<Light>();
            light.type=LightType.Directional;
            light.intensity=1.1f;
            sun.transform.rotation=Quaternion.Euler(48f,-28f,0f);
        }
        RenderSettings.ambientLight=new Color(.55f,.55f,.58f);
    }

    private GameObject Cube(string name,Vector3 position,Vector3 scale,Material material,Transform parent)
    {
        GameObject item=GameObject.CreatePrimitive(PrimitiveType.Cube);
        item.name=name; item.transform.SetParent(parent);
        item.transform.position=position; item.transform.localScale=scale;
        item.GetComponent<Renderer>().material=material;
        return item;
    }

    private Material MakeMaterial(Color color)
    {
        Shader shader=Shader.Find("Universal Render Pipeline/Lit");
        if(!shader)shader=Shader.Find("Standard");
        Material material=new Material(shader); material.color=color; return material;
    }
}