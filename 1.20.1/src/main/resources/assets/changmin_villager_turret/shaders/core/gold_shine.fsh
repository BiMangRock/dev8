#version 150

uniform sampler2D Sampler0;
uniform float GameTime; // 하루(24000틱)를 0~1로

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 map = texture(Sampler0, texCoord0);
    float seconds = fract(GameTime * 400.0) * 3.0;      // 60틱마다 한 번
    float passed = (seconds - 0.3) / 1.3 - map.r;       // 빨강: 빛줄기가 지나가는 때
    float band = passed > 0.0 && passed < 0.045 ? 0.6 : passed > 0.07 && passed < 0.085 ? 0.35 : 0.0;
    float strength = band * map.g;                      // 초록: 세기
    if (strength <= 0.01) discard;
    fragColor = vec4(1.0, 0.985, 0.9, strength);
}
