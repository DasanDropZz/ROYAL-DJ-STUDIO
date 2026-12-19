using UnityEngine;
using UnityEngine.UI;

public class HeroPhotoCreator : MonoBehaviour
{
    public RawImage photoPreview;
    public string selectedImagePath;

    // Connect a native Android gallery picker plugin to this method.
    // This placeholder intentionally does not claim to create a 3D face model.
    public void SetSelectedPhoto(Texture2D image, string sourcePath = "")
    {
        if (!image) return;
        selectedImagePath = sourcePath;
        if (photoPreview)
        {
            photoPreview.texture = image;
            photoPreview.gameObject.SetActive(true);
        }
    }

    public void ClearPhoto()
    {
        selectedImagePath = "";
        if (photoPreview) photoPreview.texture = null;
    }
}
