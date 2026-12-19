using UnityEngine;
using UnityEngine.Events;
namespace RoyalRage
{
    public class LocalDuelManager:MonoBehaviour
    {
        [SerializeField] private HeroHealth playerOne;
        [SerializeField] private HeroHealth playerTwo;
        [SerializeField] private UnityEvent<int> onRoundWinner;
        [SerializeField] private UnityEvent onDraw;
        private bool roundEnded;
        private void Update()
        {
            if(roundEnded||!playerOne||!playerTwo)return;
            bool p1=playerOne.CurrentHealth<=0f, p2=playerTwo.CurrentHealth<=0f;
            if(!p1&&!p2)return;
            roundEnded=true;
            if(p1&&p2)onDraw?.Invoke();
            else onRoundWinner?.Invoke(p1?2:1);
        }
        public void StartNextRound()
        {
            if(playerOne)playerOne.ResetHealth();
            if(playerTwo)playerTwo.ResetHealth();
            roundEnded=false;
        }
    }
}