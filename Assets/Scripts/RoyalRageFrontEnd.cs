using System.IO;
using UnityEngine;


// Lightweight runtime front end for the greybox. Replace OnGUI with authored Canvas UI for release.
public class RoyalRageFrontEnd : MonoBehaviour
{
    private enum ScreenState { MainMenu, CharacterSelect, Playing }
    private ScreenState state = ScreenState.MainMenu;
    private RoyalRagePrototypeBootstrap bootstrap;
    private int selectedHero;
    private Texture2D customPhoto;
    private string photoStatus = "Choose a hero. Your custom photo is optional.";

    private readonly string[] heroNames = { "ROYAL", "SHADOW", "PHANTOM" };
    private readonly Color[] heroColors = {
        new Color(.12f,.18f,.28f), new Color(.12f,.12f,.16f), new Color(.20f,.10f,.28f)
    };

    public void Initialize(RoyalRagePrototypeBootstrap owner)
    {
        bootstrap = owner;
        selectedHero = Mathf.Clamp(PlayerPrefs.GetInt("RR_HeroStyle", 0), 0, heroNames.Length - 1);
        LoadSavedPhoto();
    }

    private void OnGUI()
    {
        if (state == ScreenState.Playing) return;
        // Scale the temporary menu against the actual landscape display size.
        float uiScale = Mathf.Clamp(Screen.height / 800f, .85f, 1.6f);
        float w = Mathf.Min(Screen.width * .82f, Screen.height * 1.55f);
        float x = (Screen.width - w) * .5f;
        float y = Screen.height * .10f;
        float h = Screen.height * .80f;
        GUI.Box(new Rect(x, y, w, h), GUIContent.none);
        GUIStyle heading = new GUIStyle(GUI.skin.label) {
            alignment = TextAnchor.MiddleCenter, fontSize = Mathf.RoundToInt(32f * uiScale),
            fontStyle = FontStyle.Bold, normal = { textColor = new Color(1f,.78f,.2f) }
        };
        GUIStyle body = new GUIStyle(GUI.skin.label) {
            alignment = TextAnchor.MiddleCenter, fontSize = Mathf.RoundToInt(19f * uiScale),
            wordWrap = true, normal = { textColor = Color.white }
        };
        GUI.Label(new Rect(x + 12, y + 12, w - 24, 55), "ROYAL RAGE", heading);

        if (state == ScreenState.MainMenu)
        {
            GUI.Label(new Rect(x + 20, y + 76, w - 40, 54),
                "CHENNAI OPEN-WORLD ACTION  •  OFFLINE STORY", body);
            if (GUI.Button(new Rect(x + w*.18f, y + h*.42f, w*.64f, 58f * uiScale), "PLAY STORY"))
                state = ScreenState.CharacterSelect;
            if (GUI.Button(new Rect(x + w*.18f, y + h*.42f + 72f * uiScale, w*.64f, 52f * uiScale), "CHARACTER SELECT"))
                state = ScreenState.CharacterSelect;
            GUI.Label(new Rect(x + 24, y + h - 72, w - 48, 48),
                "10 power levels • Street fights • Boss battles", body);
        }
        else
        {
            GUI.Label(new Rect(x + 20, y + 68, w - 40, 42), "SELECT YOUR HERO", body);
            float buttonW = (w - 56f * uiScale) / 3f;
            for (int i = 0; i < heroNames.Length; i++)
            {
                Rect r = new Rect(x + 14f * uiScale + i*(buttonW + 14f * uiScale), y + 126f * uiScale, buttonW, 58f * uiScale);
                GUI.backgroundColor = i == selectedHero ? new Color(1f,.72f,.18f) : Color.gray;
                if (GUI.Button(r, heroNames[i])) selectedHero = i;
            }
            GUI.backgroundColor = Color.white;
            Rect photoRect = new Rect(x + 22f * uiScale, y + 202f * uiScale, 112f * uiScale, 112f * uiScale);
            GUI.Box(photoRect, GUIContent.none);
            if (customPhoto) GUI.DrawTexture(photoRect, customPhoto, ScaleMode.ScaleToFit);
            GUI.Label(new Rect(x + 144f * uiScale, y + 204f * uiScale, w - 166f * uiScale, 46f * uiScale), photoStatus, body);
            if (GUI.Button(new Rect(x + 144f * uiScale, y + 254f * uiScale, w - 166f * uiScale, 48f * uiScale), "UPLOAD YOUR PHOTO"))
                PickPhoto();
            if (GUI.Button(new Rect(x + 22f * uiScale, y + h - 132f * uiScale, w - 44f * uiScale, 48f * uiScale), "START GAME"))
            {
                PlayerPrefs.SetInt("RR_HeroStyle", selectedHero);
                PlayerPrefs.Save();
                state = ScreenState.Playing;
                if (bootstrap) bootstrap.BuildPrototype();
            }
            if (GUI.Button(new Rect(x + 22f * uiScale, y + h - 72f * uiScale, w - 44f * uiScale, 42f * uiScale), "BACK"))
                state = ScreenState.MainMenu;
        }
    }

    private void PickPhoto()
    {
NativeGallery.GetImageFromGallery(path =>
        {
            if (string.IsNullOrEmpty(path))
            {
                photoStatus = "No photo selected.";
                return;
            }

            Texture2D pickedTexture = NativeGallery.LoadImageAtPath(path, 1024, false);
            if (pickedTexture == null)
            {
                photoStatus = "Could not load that image. Please choose another photo.";
                return;
            }

            string savedPath = Path.Combine(Application.persistentDataPath, "royal_rage_custom_hero.jpg");
            File.WriteAllBytes(savedPath, pickedTexture.EncodeToJPG(90));
            if (customPhoto) Destroy(customPhoto);
            customPhoto = pickedTexture;
            photoStatus = "Hero photo selected and saved.";
        }, "Choose your hero photo", "image/*");
    }

    private void LoadSavedPhoto()
    {
        string path = Path.Combine(Application.persistentDataPath, "royal_rage_custom_hero.jpg");
        if (!File.Exists(path)) return;
        byte[] bytes = File.ReadAllBytes(path);
        Texture2D texture = new Texture2D(2, 2, TextureFormat.RGBA32, false);
        if (texture.LoadImage(bytes)) customPhoto = texture;
        else Destroy(texture);
    }

    public static Color GetSelectedHeroColor()
    {
        int index = Mathf.Clamp(PlayerPrefs.GetInt("RR_HeroStyle", 0), 0, 2);
        Color[] colors = { new Color(.12f,.18f,.28f), new Color(.12f,.12f,.16f), new Color(.20f,.10f,.28f) };
        return colors[index];
    }

    public static Texture2D LoadCustomHeroPhoto()
    {
        string path = Path.Combine(Application.persistentDataPath, "royal_rage_custom_hero.jpg");
        if (!File.Exists(path)) return null;
        Texture2D texture = new Texture2D(2, 2, TextureFormat.RGBA32, false);
        if (texture.LoadImage(File.ReadAllBytes(path))) return texture;
        Destroy(texture);
        return null;
    }
}