using UnityEngine;

namespace RoyalRage
{
    // Runtime particle bursts for power abilities; no external VFX package required.
    public class PowerAbilityVisuals : MonoBehaviour
    {
        private Transform origin;

        public void Configure(Transform castOrigin) { origin = castOrigin; }

        public void Play(Color tint, float radius, int count)
        {
            Vector3 position = origin ? origin.position : transform.position + Vector3.up;
            GameObject effect = new GameObject("RoyalRage_PowerBurst");
            effect.transform.position = position;
            ParticleSystem particles = effect.AddComponent<ParticleSystem>();
            var main = particles.main;
            main.duration = .55f;
            main.loop = false;
            main.startLifetime = new ParticleSystem.MinMaxCurve(.25f,.65f);
            main.startSpeed = new ParticleSystem.MinMaxCurve(3f,8f);
            main.startSize = new ParticleSystem.MinMaxCurve(.08f,.22f);
            main.startColor = tint;
            main.maxParticles = count;
            main.simulationSpace = ParticleSystemSimulationSpace.World;
            var emission = particles.emission;
            emission.rateOverTime = 0;
            emission.SetBursts(new[] { new ParticleSystem.Burst(0f,(short)count) });
            var shape = particles.shape;
            shape.shapeType = ParticleSystemShapeType.Sphere;
            shape.radius = radius;
            var color = particles.colorOverLifetime;
            color.enabled = true;
            Gradient gradient = new Gradient();
            gradient.SetKeys(
                new[] { new GradientColorKey(tint,0f), new GradientColorKey(Color.white,.35f), new GradientColorKey(tint,1f) },
                new[] { new GradientAlphaKey(1f,0f), new GradientAlphaKey(.8f,.45f), new GradientAlphaKey(0f,1f) });
            color.color = gradient;
            particles.Play();
            Destroy(effect,1.5f);
        }
    }
}